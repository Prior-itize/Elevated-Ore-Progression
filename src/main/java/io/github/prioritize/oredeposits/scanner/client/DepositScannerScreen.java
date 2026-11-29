package io.github.prioritize.oredeposits.scanner.client;

import java.util.ArrayList;
import java.util.List;

import org.joml.Matrix4f;

import io.github.prioritize.oredeposits.Config;
import io.github.prioritize.oredeposits.deposit.DepositTier;
import io.github.prioritize.oredeposits.scanner.DepositScannerItem;
import io.github.prioritize.oredeposits.scanner.ScanResultPayload;
import io.github.prioritize.oredeposits.scanner.ScannerData;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.MeshData;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;

/**
 * The scanner's sonar screen: green-on-black rings and crosshair, a turning sweep with a fading wedge behind it, the
 * scanned chunks as a faint grid, and a glowing dot per deposit, coloured by size. Dots light up as the sweep passes
 * and fade until the next pass. Hover a dot to see what and where it is.
 */
public class DepositScannerScreen extends Screen {
    private static final int GREEN = 0x33FF66, DIM = 0x1E8F3C, FAINT = 0x0F4A20;
    /** Small, Moderate, Large, GIGANTIC, Bottomless. */
    static final int[] COLORS = {0x7CFF6B, 0xFFE14D, 0xFF9A2E, 0xFF4040, 0xD070FF};
    private static final float WEDGE_DEGREES = 70;

    private record Blip(float sx, float sy, int kind, int y, int dist) {}

    public DepositScannerScreen() {
        super(Component.translatable("oredeposits.scanner.title"));
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public void tick() {
        if (minecraft != null && minecraft.player != null && !DepositScannerItem.isHolding(minecraft.player))
            onClose(); // put away or dropped
    }

    @Override
    public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        g.fill(0, 0, width, height, 0xF0020A04);
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        super.render(g, mouseX, mouseY, partialTick);
        Player player = minecraft.player;
        if (player == null)
            return;
        int cx = width / 2, cy = height / 2 + 4;
        float r = Math.min(width, height) / 2f - 34;
        double sweepSec = Config.get(Config.RADAR_SWEEP_SECONDS);
        float sweep = (float) ((System.currentTimeMillis() % (long) (sweepSec * 1000)) / (sweepSec * 1000) * 360);
        boolean headingUp = Config.get(Config.RADAR_HEADING_UP);
        float yaw = headingUp ? player.getViewYRot(partialTick) : 180; // 180 = facing north, so north is up

        ScanResultPayload scan = ScannerData.latest;
        boolean fresh = scan != null && System.currentTimeMillis() - ScannerData.receivedAtMillis < 5000;
        double px = player.getX(), pz = player.getZ();
        float range = 24;
        if (fresh) {
            double far = 0;
            for (int i = 0; i < 4; i++) {
                double x = scan.minX() + (i % 2) * scan.size() - px, z = scan.minZ() + (i / 2) * scan.size() - pz;
                far = Math.max(far, Math.sqrt(x * x + z * z));
            }
            range = (float) Math.ceil(far / 8) * 8;
        }
        float scale = r / range;
        float sin = Mth.sin(yaw * Mth.DEG_TO_RAD), cos = Mth.cos(yaw * Mth.DEG_TO_RAD);

        g.flush();
        Shapes s = new Shapes(g.pose().last().pose());
        // scanned chunks: faint grid (rotated with the view)
        if (fresh) {
            for (int i = 0; i <= scan.size(); i += 16) {
                double x0 = scan.minX() - px, z0 = scan.minZ() - pz;
                line(s, cx, cy, scale, sin, cos, x0 + i, z0, x0 + i, z0 + scan.size(), FAINT, 0.9f);
                line(s, cx, cy, scale, sin, cos, x0, z0 + i, x0 + scan.size(), z0 + i, FAINT, 0.9f);
            }
        }
        // rings and crosshair
        for (int i = 1; i <= 4; i++)
            s.ring(cx, cy, r * i / 4, i == 4 ? 1.5f : 1f, i == 4 ? GREEN : DIM, i == 4 ? 0.9f : 0.7f);
        s.quadLine(cx - r, cy, cx + r, cy, 1, DIM, 0.7f);
        s.quadLine(cx, cy - r, cx, cy + r, 1, DIM, 0.7f);
        // sweep wedge and line
        for (int i = 0; i < 24; i++) {
            float a0 = sweep - WEDGE_DEGREES * (i + 1) / 24, a1 = sweep - WEDGE_DEGREES * i / 24;
            s.sector(cx, cy, r, a0, a1, GREEN, 0.32f * (1 - i / 24f));
        }
        float sr = sweep * Mth.DEG_TO_RAD;
        s.quadLine(cx, cy, cx + r * Mth.sin(sr), cy - r * Mth.cos(sr), 2, GREEN, 1);

        // blips
        List<Blip> blips = new ArrayList<>();
        if (fresh) {
            for (int e : scan.entries()) {
                double wx = scan.minX() + ScanResultPayload.dx(e) + 0.5 - px, wz = scan.minZ() + ScanResultPayload.dz(e) + 0.5 - pz;
                float[] p = toScreen(wx, wz, sin, cos);
                float sx = cx + p[0] * scale, sy = cy + p[1] * scale;
                blips.add(new Blip(sx, sy, ScanResultPayload.kind(e), ScanResultPayload.y(e), (int) Math.round(Math.sqrt(wx * wx + wz * wz))));
            }
        }
        for (Blip b : blips) {
            float ang = (float) Math.toDegrees(Math.atan2(b.sx - cx, -(b.sy - cy)));
            float since = ((sweep - ang) % 360 + 360) % 360;
            float glow = Math.max(0.35f, 1 - since / 330f);
            int color = COLORS[Math.min(b.kind, COLORS.length - 1)];
            s.disc(b.sx, b.sy, 6, color, 0.22f * glow);
            s.disc(b.sx, b.sy, 3.5f, color, 0.45f * glow);
            s.disc(b.sx, b.sy, 2, color, glow);
        }
        // the player
        s.triangle(cx, cy - 5, cx - 3.5f, cy + 3.5f, cx + 3.5f, cy + 3.5f, 0xFFFFFF, 0.9f);
        s.draw();

        // north marker
        float[] n = toScreen(0, -1, sin, cos);
        g.drawCenteredString(font, "N", (int) (cx + n[0] * (r + 9)), (int) (cy + n[1] * (r + 9)) - 4, GREEN);

        // header and footer text
        int top = 8;
        g.drawString(font, Component.translatable("oredeposits.scanner.scan_deg", (int) sweep), 12, top, GREEN, false);
        Component targets = Component.translatable("oredeposits.scanner.targets", fresh ? blips.size() : 0);
        g.drawString(font, targets, width - 12 - font.width(targets), top, GREEN, false);
        g.drawCenteredString(font, Component.translatable("oredeposits.scanner.range", (int) range), width / 2, top, DIM);
        Component status;
        if (!fresh)
            status = Component.translatable("oredeposits.scanner.scanning");
        else if (blips.isEmpty())
            status = Component.translatable("oredeposits.scanner.none");
        else {
            Blip near = blips.stream().min((a, b) -> Integer.compare(a.dist, b.dist)).get();
            status = Component.translatable("oredeposits.scanner.nearest", near.dist, near.y);
        }
        g.drawString(font, status, 12, top + 12, DIM, false);
        if (Config.get(Config.RADAR_LEGEND))
            legend(g);

        // hover
        for (Blip b : blips)
            if ((mouseX - b.sx) * (mouseX - b.sx) + (mouseY - b.sy) * (mouseY - b.sy) <= 25) {
                g.renderTooltip(font, describe(b, player), mouseX, mouseY);
                break;
            }
    }

    private void legend(GuiGraphics g) {
        int y = height - 14;
        List<Component> names = new ArrayList<>();
        for (DepositTier t : DepositTier.values())
            names.add(Component.translatable(t.translationKey()));
        names.add(Component.translatable("oredeposits.scanner.legend.bottomless"));
        int total = 0;
        for (Component c : names)
            total += 12 + font.width(c) + 10;
        int x = (width - total) / 2;
        for (int i = 0; i < names.size(); i++) {
            g.fill(x, y + 1, x + 7, y + 8, 0xFF000000 | COLORS[i]);
            g.drawString(font, names.get(i), x + 11, y, COLORS[i], false);
            x += 12 + font.width(names.get(i)) + 10;
        }
    }

    private List<FormattedCharSequence> describe(Blip b, Player player) {
        List<FormattedCharSequence> lines = new ArrayList<>();
        Component name = b.kind >= ScanResultPayload.KIND_BOTTOMLESS
                ? Component.translatable("oredeposits.scanner.dot.bottomless")
                : Component.translatable("oredeposits.scanner.dot.deposit",
                        Component.translatable(DepositTier.byOrdinal(b.kind).translationKey()));
        lines.add(name.copy().withColor(COLORS[Math.min(b.kind, COLORS.length - 1)]).getVisualOrderText());
        int dy = b.y - player.getBlockY();
        Component rel = dy > 1 ? Component.translatable("oredeposits.scanner.dot.above", dy)
                : dy < -1 ? Component.translatable("oredeposits.scanner.dot.below", -dy)
                : Component.translatable("oredeposits.scanner.dot.level");
        lines.add(Component.translatable("oredeposits.scanner.dot.where", b.dist, b.y, rel).getVisualOrderText());
        return lines;
    }

    /** World offset (east, south) to screen offset (right, down), turned so the view direction points up. */
    private static float[] toScreen(double dx, double dz, float sin, float cos) {
        // forward = (-sin, cos), right = (-cos, -sin) in (x, z)
        double right = dx * -cos + dz * -sin, fwd = dx * -sin + dz * cos;
        return new float[] {(float) right, (float) -fwd};
    }

    private static void line(Shapes s, int cx, int cy, float scale, float sin, float cos,
                             double x0, double z0, double x1, double z1, int color, float alpha) {
        float[] a = toScreen(x0, z0, sin, cos), b = toScreen(x1, z1, sin, cos);
        s.quadLine(cx + a[0] * scale, cy + a[1] * scale, cx + b[0] * scale, cy + b[1] * scale, 1, color, alpha);
    }

    /** Collects coloured triangles and draws them in one go. */
    private static final class Shapes {
        private final Matrix4f pose;
        private final BufferBuilder buf;
        private boolean empty = true;

        Shapes(Matrix4f pose) {
            this.pose = pose;
            this.buf = Tesselator.getInstance().begin(VertexFormat.Mode.TRIANGLES, DefaultVertexFormat.POSITION_COLOR);
        }

        void vertex(float x, float y, int rgb, float a) {
            buf.addVertex(pose, x, y, 0).setColor((rgb >> 16) & 255, (rgb >> 8) & 255, rgb & 255, (int) (Mth.clamp(a, 0, 1) * 255));
            empty = false;
        }

        void triangle(float x0, float y0, float x1, float y1, float x2, float y2, int rgb, float a) {
            vertex(x0, y0, rgb, a);
            vertex(x1, y1, rgb, a);
            vertex(x2, y2, rgb, a);
        }

        void quad(float x0, float y0, float x1, float y1, float x2, float y2, float x3, float y3, int rgb, float a) {
            triangle(x0, y0, x1, y1, x2, y2, rgb, a);
            triangle(x0, y0, x2, y2, x3, y3, rgb, a);
        }

        void quadLine(float x0, float y0, float x1, float y1, float w, int rgb, float a) {
            float dx = x1 - x0, dy = y1 - y0, len = Mth.sqrt(dx * dx + dy * dy);
            if (len < 1e-3f)
                return;
            float nx = -dy / len * w / 2, ny = dx / len * w / 2;
            quad(x0 + nx, y0 + ny, x1 + nx, y1 + ny, x1 - nx, y1 - ny, x0 - nx, y0 - ny, rgb, a);
        }

        void ring(float cx, float cy, float r, float w, int rgb, float a) {
            int seg = Math.max(32, (int) r);
            for (int i = 0; i < seg; i++) {
                float t0 = Mth.TWO_PI * i / seg, t1 = Mth.TWO_PI * (i + 1) / seg;
                float ri = r - w / 2, ro = r + w / 2;
                quad(cx + ri * Mth.cos(t0), cy + ri * Mth.sin(t0), cx + ro * Mth.cos(t0), cy + ro * Mth.sin(t0),
                        cx + ro * Mth.cos(t1), cy + ro * Mth.sin(t1), cx + ri * Mth.cos(t1), cy + ri * Mth.sin(t1), rgb, a);
            }
        }

        /** Pie slice between two angles in degrees, clockwise from straight up. */
        void sector(float cx, float cy, float r, float a0, float a1, int rgb, float a) {
            int seg = 3;
            for (int i = 0; i < seg; i++) {
                float t0 = (a0 + (a1 - a0) * i / seg) * Mth.DEG_TO_RAD, t1 = (a0 + (a1 - a0) * (i + 1) / seg) * Mth.DEG_TO_RAD;
                triangle(cx, cy, cx + r * Mth.sin(t0), cy - r * Mth.cos(t0), cx + r * Mth.sin(t1), cy - r * Mth.cos(t1), rgb, a);
            }
        }

        void disc(float cx, float cy, float r, int rgb, float a) {
            int seg = 16;
            for (int i = 0; i < seg; i++) {
                float t0 = Mth.TWO_PI * i / seg, t1 = Mth.TWO_PI * (i + 1) / seg;
                triangle(cx, cy, cx + r * Mth.cos(t1), cy + r * Mth.sin(t1), cx + r * Mth.cos(t0), cy + r * Mth.sin(t0), rgb, a);
            }
        }

        void draw() {
            MeshData mesh = buf.build();
            if (mesh == null || empty)
                return;
            RenderSystem.enableBlend();
            RenderSystem.defaultBlendFunc();
            RenderSystem.disableCull();
            RenderSystem.setShader(GameRenderer::getPositionColorShader);
            BufferUploader.drawWithShader(mesh);
            RenderSystem.enableCull();
            RenderSystem.disableBlend();
        }
    }
}
