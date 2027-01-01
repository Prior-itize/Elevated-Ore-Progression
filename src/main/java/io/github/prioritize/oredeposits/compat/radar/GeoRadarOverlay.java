package io.github.prioritize.oredeposits.compat.radar;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.joml.Matrix4f;

import com.happysg.radar.api.monitor.MonitorRadarSnapshot;
import com.happysg.radar.api.monitor.client.MonitorRadarRenderRegistry;
import com.happysg.radar.api.monitor.client.MonitorRadarRenderer;
import com.happysg.radar.api.monitor.client.MonitorRadarScreenRenderContext;
import com.happysg.radar.api.monitor.client.MonitorRadarWorldRenderContext;
import com.happysg.radar.api.radar.RadarDisplayProfiles;
import com.happysg.radar.block.monitor.MonitorBlockEntity;
import com.happysg.radar.block.monitor.MonitorProjection;
import com.happysg.radar.block.monitor.MonitorViewStore;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;

import io.github.prioritize.oredeposits.compat.RadarCompat;
import io.github.prioritize.oredeposits.deposit.DepositTier;
import io.github.prioritize.oredeposits.mineral.Mineral;
import io.github.prioritize.oredeposits.scanner.GeoScan;
import io.github.prioritize.oredeposits.scanner.ScanResultPayload;
import io.github.prioritize.oredeposits.scanner.client.Shapes;

import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.ScreenEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * Draws the chunk grid, the oil chunks and the deposits on Create: Radars' monitors and on the monitor's screen, under
 * its own sweep and contacts. Uses its add-on API: a renderer per radar type that returns false, so that the radar is
 * still drawn as usual.
 *
 * <p>Positions on a monitor are offsets from its middle, -0.5 to 0.5 across ({@link MonitorProjection.DisplayPoint}).
 */
public final class GeoRadarOverlay implements MonitorRadarRenderer {
    private static final int REFRESH_TICKS = 40;
    private static final int GRID = 0x5FE08A, OIL = 0x9A4DFF;
    private static final ResourceLocation WHITE = ResourceLocation.withDefaultNamespace("textures/misc/white.png");
    /** Radius of a radar's range circle at display scale 1. */
    private static final float CIRCLE = MonitorProjection.FIT_SCALE / 2;
    /** Denser than this, only every second (fourth, ...) chunk line is drawn. */
    private static final float MIN_GRID_STEP = 0.012f;

    private static final Map<BlockPos, Long> ASKED = new HashMap<>();
    private static ClientLevel askedIn;

    // What the monitor screen drew this frame, for its legend and tooltip.
    private static final EnumSet<Mineral> SHOWN = EnumSet.noneOf(Mineral.class);
    private static boolean drawn, shownOil;
    private static int panelLeft, panelTop, panelSize;
    private static List<Component> hovered;

    private GeoRadarOverlay() {}

    public static void register() {
        GeoRadarOverlay overlay = new GeoRadarOverlay();
        for (var profile : List.of(RadarDisplayProfiles.GROUND, RadarDisplayProfiles.SKY))
            if (!MonitorRadarRenderRegistry.has(profile.typeId()))
                MonitorRadarRenderRegistry.register(profile.typeId(), overlay);
        NeoForge.EVENT_BUS.addListener(GeoRadarOverlay::afterScreen);
    }

    /** A filled four-sided shape on the monitor. */
    private interface Canvas {
        void quad(float x0, float z0, float x1, float z1, float x2, float z2, float x3, float z3, int rgb, float alpha);
    }

    /** One radar's scan placed on the monitor: {@code origin} is world (0, 0), {@code x/z} one block east/south. */
    private record Placement(GeoScan.Result scan, float cx, float cz, Vec3 centre, float radius, float ex, float ez, float sx, float sz) {
        float x(double wx, double wz) {
            return cx + (float) ((wx - centre.x) * ex + (wz - centre.z) * sx);
        }

        float z(double wx, double wz) {
            return cz + (float) ((wx - centre.x) * ez + (wz - centre.z) * sz);
        }
    }

    @Override
    public boolean renderWorld(MonitorRadarWorldRenderContext ctx) {
        try {
            if (!(ctx.level().getBlockEntity(ctx.monitorPos()) instanceof MonitorBlockEntity monitor))
                return false;
            GeoScan.Result scan = scan(ctx.level(), ctx.monitorPos(), ctx.radar());
            if (scan == null)
                return false;
            MonitorProjection projection = MonitorProjection.create(monitor, ctx.partialTicks());
            Placement p = place(scan, projection, ctx.radar(), ctx.centerXOffset(), ctx.centerZOffset(), ctx.displayScale(), ctx.partialTicks());
            int size = ctx.monitorSize();
            float mid = 1 - size / 2f;
            VertexConsumer buffer = ctx.bufferSource().getBuffer(RenderType.entityTranslucent(WHITE));
            PoseStack.Pose pose = ctx.poseStack().last();
            float[] depth = {0.9452f};
            Canvas canvas = (x0, z0, x1, z1, x2, z2, x3, z3, rgb, alpha) -> {
                int argb = (int) (alpha * 255) << 24 | rgb;
                vertex(buffer, pose, mid + x0 * size, depth[0], mid + z0 * size, argb);
                vertex(buffer, pose, mid + x1 * size, depth[0], mid + z1 * size, argb);
                vertex(buffer, pose, mid + x2 * size, depth[0], mid + z2 * size, argb);
                vertex(buffer, pose, mid + x3 * size, depth[0], mid + z3 * size, argb);
            };
            oil(canvas, p);
            depth[0] = 0.9455f;
            grid(canvas, p, 0.0045f);
            depth[0] = 0.9462f;
            dots(canvas, p, 1, null);
            depth[0] = 0.9466f;
            dots(canvas, p, 0.72f, null);
        } catch (LinkageError e) {
            RadarCompat.warn(e);
        }
        return false;
    }

    private static void vertex(VertexConsumer buffer, PoseStack.Pose pose, float x, float y, float z, int argb) {
        buffer.addVertex(pose, x, y, z).setColor(argb).setUv(0.5f, 0.5f).setOverlay(OverlayTexture.NO_OVERLAY)
                .setLight(LightTexture.FULL_BRIGHT).setNormal(pose, 0, 1, 0);
    }

    @Override
    public boolean renderScreen(MonitorRadarScreenRenderContext ctx) {
        try {
            if (!(ctx.level().getBlockEntity(ctx.monitorPos()) instanceof MonitorBlockEntity monitor))
                return false;
            GeoScan.Result scan = scan(ctx.level(), ctx.monitorPos(), ctx.radar());
            if (scan == null)
                return false;
            // The screen's own pan and zoom are in the context; only directions are needed from the projection.
            float halfSpan = ctx.radar().range() / Math.max(0.01f, ctx.displayScale());
            MonitorProjection.View stored = MonitorViewStore.get(Minecraft.getInstance(), ctx.monitorPos()).orElse(null);
            boolean locked = stored != null && stored.lockedToSublevel();
            MonitorProjection projection = MonitorProjection.create(monitor, new MonitorProjection.View(0, 0, halfSpan,
                    ctx.viewRotationDegrees(), locked, locked ? stored.lockedSublevelId() : null), ctx.partialTicks());
            Placement p = place(scan, projection, ctx.radar(), ctx.centerXOffset(), ctx.centerZOffset(), ctx.displayScale(), ctx.partialTicks());

            int size = ctx.uiSize();
            float midX = ctx.left() + size / 2f, midY = ctx.top() + size / 2f;
            GuiGraphics g = ctx.graphics();
            g.flush();
            Shapes shapes = new Shapes(new Matrix4f(g.pose().last().pose()));
            Canvas canvas = (x0, z0, x1, z1, x2, z2, x3, z3, rgb, alpha) -> shapes.quad(midX + x0 * size, midY + z0 * size,
                    midX + x1 * size, midY + z1 * size, midX + x2 * size, midY + z2 * size, midX + x3 * size, midY + z3 * size, rgb, alpha);
            oil(canvas, p);
            grid(canvas, p, 1f / size);
            dots(canvas, p, 1, null);
            Minecraft mc = Minecraft.getInstance();
            double mx = mc.mouseHandler.xpos() * mc.getWindow().getGuiScaledWidth() / mc.getWindow().getScreenWidth();
            double my = mc.mouseHandler.ypos() * mc.getWindow().getGuiScaledHeight() / mc.getWindow().getScreenHeight();
            float[] mouse = {(float) (mx - midX) / size, (float) (my - midY) / size};
            dots(canvas, p, 0.72f, mouse);
            shapes.draw();

            drawn = true;
            panelLeft = ctx.left();
            panelTop = ctx.top();
            panelSize = size;
            scan.dots().forEach(d -> SHOWN.add(mineral(d)));
            shownOil |= !scan.oil().isEmpty();
            if (hovered == null)
                hovered = oilAt(p, mouse);
        } catch (LinkageError e) {
            RadarCompat.warn(e);
        }
        return false;
    }

    private static Placement place(GeoScan.Result scan, MonitorProjection projection, MonitorRadarSnapshot radar,
                                   float cx, float cz, float displayScale, float partialTicks) {
        MonitorProjection.DisplayPoint east = projection.projectWorldVector(new Vec3(1, 0, 0));
        MonitorProjection.DisplayPoint south = projection.projectWorldVector(new Vec3(0, 0, 1));
        float f = MonitorProjection.FIT_SCALE;
        return new Placement(scan, cx, cz, projection.radarWorldCenter(radar), CIRCLE * displayScale,
                east.xOffset() * f, east.zOffset() * f, south.xOffset() * f, south.zOffset() * f);
    }

    /** The latest scan of a radar with a plate, asking for a new one now and then while it is on a monitor. */
    private static GeoScan.Result scan(ClientLevel level, BlockPos monitor, MonitorRadarSnapshot radar) {
        if (askedIn != level) {
            askedIn = level;
            ASKED.clear();
            GeoScan.clear();
        }
        long now = level.getGameTime();
        Long last = ASKED.get(radar.radarPos());
        if (last == null || now < last || now - last >= REFRESH_TICKS) {
            ASKED.put(radar.radarPos(), now);
            PacketDistributor.sendToServer(new GeoScan.Request(monitor, radar.radarPos()));
        }
        GeoScan.Result scan = GeoScan.latest(radar.radarPos());
        return scan != null && scan.plate() ? scan : null;
    }

    private static void oil(Canvas canvas, Placement p) {
        for (GeoScan.OilChunk c : p.scan.oil()) {
            double x = p.scan.minX() + c.dx() * 16, z = p.scan.minZ() + c.dz() * 16;
            canvas.quad(p.x(x, z), p.z(x, z), p.x(x + 16, z), p.z(x + 16, z), p.x(x + 16, z + 16), p.z(x + 16, z + 16),
                    p.x(x, z + 16), p.z(x, z + 16), OIL, c.bottomless() ? 0.9f : 0.55f);
        }
    }

    /** Chunk borders inside the radar's circle. */
    private static void grid(Canvas canvas, Placement p, float width) {
        float perBlock = Mth.sqrt(p.ex * p.ex + p.ez * p.ez);
        if (perBlock <= 0)
            return;
        double range = p.radius / perBlock;
        int step = 16;
        while (step * perBlock < MIN_GRID_STEP)
            step *= 2;
        for (int axis = 0; axis < 2; axis++) {
            double mid = axis == 0 ? p.centre.x : p.centre.z, other = axis == 0 ? p.centre.z : p.centre.x;
            for (double at = Math.ceil((mid - range) / step) * step; at <= mid + range; at += step) {
                double reach = Math.sqrt(Math.max(0, range * range - (at - mid) * (at - mid)));
                double x0 = axis == 0 ? at : other - reach, z0 = axis == 0 ? other - reach : at;
                double x1 = axis == 0 ? at : other + reach, z1 = axis == 0 ? other + reach : at;
                line(canvas, p.x(x0, z0), p.z(x0, z0), p.x(x1, z1), p.z(x1, z1), width, GRID, 0.22f);
            }
        }
    }

    private static void line(Canvas canvas, float x0, float z0, float x1, float z1, float w, int rgb, float alpha) {
        float dx = x1 - x0, dz = z1 - z0, len = Mth.sqrt(dx * dx + dz * dz);
        if (len < 1e-5f)
            return;
        float nx = -dz / len * w / 2, nz = dx / len * w / 2;
        canvas.quad(x0 + nx, z0 + nz, x1 + nx, z1 + nz, x1 - nx, z1 - nz, x0 - nx, z0 - nz, rgb, alpha);
    }

    /** Scale 1 draws the outline discs (white for bottomless deposits, dark otherwise), below 1 the coloured inside. */
    private static void dots(Canvas canvas, Placement p, float scale, float[] mouse) {
        ScanResultPayload.Dot nearest = null;
        float best = 0.014f * 0.014f;
        for (ScanResultPayload.Dot d : p.scan.dots()) {
            double wx = p.scan.minX() + d.dx() + 0.5, wz = p.scan.minZ() + d.dz() + 0.5;
            float x = p.x(wx, wz), z = p.z(wx, wz);
            boolean bottomless = d.kind() == ScanResultPayload.KIND_BOTTOMLESS;
            float r = (bottomless ? 0.013f : 0.0075f + 0.0015f * d.kind()) * scale;
            int rgb = scale < 1 ? color(mineral(d)) : bottomless ? 0xFFFFFF : 0x101810;
            // An octagon out of three quads.
            float a = r * 0.414f;
            canvas.quad(x - a, z - r, x + a, z - r, x + r, z - a, x - r, z - a, rgb, 1);
            canvas.quad(x - r, z - a, x + r, z - a, x + r, z + a, x - r, z + a, rgb, 1);
            canvas.quad(x - r, z + a, x + r, z + a, x + a, z + r, x - a, z + r, rgb, 1);
            if (mouse != null) {
                float dist = (x - mouse[0]) * (x - mouse[0]) + (z - mouse[1]) * (z - mouse[1]);
                if (dist < best) {
                    best = dist;
                    nearest = d;
                }
            }
        }
        if (nearest != null)
            hovered = List.of(name(nearest), Component.translatable("oredeposits.radar.at",
                    p.scan.minX() + nearest.dx(), nearest.y(), p.scan.minZ() + nearest.dz()).withStyle(ChatFormatting.GRAY));
    }

    private static List<Component> oilAt(Placement p, float[] mouse) {
        for (GeoScan.OilChunk c : p.scan.oil()) {
            double x = p.scan.minX() + c.dx() * 16, z = p.scan.minZ() + c.dz() * 16;
            float perBlock = Mth.sqrt(p.ex * p.ex + p.ez * p.ez);
            float dx = mouse[0] - p.x(x + 8, z + 8), dz = mouse[1] - p.z(x + 8, z + 8);
            if (Math.abs(dx * p.ex + dz * p.ez) <= 8 * perBlock * perBlock && Math.abs(dx * p.sx + dz * p.sz) <= 8 * perBlock * perBlock)
                return List.of(Component.translatable(c.bottomless() ? "oredeposits.radar.oil_bottomless" : "oredeposits.radar.oil").withColor(OIL | 0x404040),
                        Component.translatable("oredeposits.radar.chunk", (int) x + 8, (int) z + 8).withStyle(ChatFormatting.GRAY));
        }
        return null;
    }

    private static Component name(ScanResultPayload.Dot d) {
        boolean bottomless = d.kind() == ScanResultPayload.KIND_BOTTOMLESS;
        Component block = Component.translatable("block.oredeposits." + (bottomless ? "bottomless_" : "") + mineral(d).id() + "_deposit");
        return (bottomless ? block.copy() : Component.translatable("oredeposits.radar.sized", block,
                Component.translatable(DepositTier.byOrdinal(d.kind()).translationKey()))).withColor(color(mineral(d)));
    }

    private static Mineral mineral(ScanResultPayload.Dot d) {
        return Mineral.values()[Mth.clamp(d.mineral(), 0, Mineral.values().length - 1)];
    }

    private static int color(Mineral mineral) {
        return switch (mineral) {
            case IRON -> 0xE0B896;
            case COPPER -> 0xF07A3C;
            case GOLD -> 0xFFD92E;
            case ANDESITE -> 0x9AA0A0;
            case ZINC -> 0x9FE3C0;
            case QUARTZ -> 0xFFF6F0;
            case REDSTONE -> 0xFF2A2A;
        };
    }

    /** Legend and tooltip, on top of the finished monitor screen. */
    private static void afterScreen(ScreenEvent.Render.Post event) {
        if (!drawn)
            return;
        GuiGraphics g = event.getGuiGraphics();
        var font = Minecraft.getInstance().font;
        List<Component> names = new ArrayList<>();
        List<Integer> colors = new ArrayList<>();
        for (Mineral m : SHOWN) {
            names.add(Component.translatable("oredeposits.radar.legend." + m.id()));
            colors.add(color(m));
        }
        if (shownOil) {
            names.add(Component.translatable("oredeposits.radar.oil"));
            colors.add(OIL);
        }
        int w = names.stream().mapToInt(font::width).max().orElse(0) + 20;
        // Beside the panel if there is room, else over its corner.
        int x = Math.max(4, panelLeft - w - 6), y = panelTop + panelSize - names.size() * 11 - 6;
        if (!names.isEmpty())
            g.fill(x, y - 4, x + w, y + names.size() * 11, 0xB0081008);
        for (int i = 0; i < names.size(); i++) {
            g.fill(x + 4, y + i * 11, x + 11, y + i * 11 + 7, 0xFF000000 | colors.get(i));
            g.drawString(font, names.get(i), x + 15, y + i * 11, 0xE0E0E0, false);
        }
        if (hovered != null)
            g.renderComponentTooltip(font, hovered, event.getMouseX(), event.getMouseY());
        drawn = shownOil = false;
        hovered = null;
        SHOWN.clear();
    }
}
