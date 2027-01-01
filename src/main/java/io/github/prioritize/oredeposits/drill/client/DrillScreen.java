package io.github.prioritize.oredeposits.drill.client;

import java.util.ArrayList;
import java.util.List;

import io.github.prioritize.oredeposits.deposit.DepositTier;
import io.github.prioritize.oredeposits.drill.DepositDrillBlockEntity;
import io.github.prioritize.oredeposits.drill.DrillMenu;
import io.github.prioritize.oredeposits.registry.ModDataComponents;

import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.world.entity.player.Inventory;

/** Drill info and the dock toggle, drawn in Create's brass-and-andesite colours (no texture needed). */
public class DrillScreen extends AbstractContainerScreen<DrillMenu> {
    private static final int BORDER = 0xFF5A4630, FILL = 0xFF8B7A63, INNER = 0xFF2B2622, TITLE = 0xFFF2D08A;
    private static final int SLOT = 0xFF4A4038, SLOT_DARK = 0xFF1A1613;
    /** Width of the info panel; the slots are to its right. */
    private static final int PANEL = 204;
    private Button dockButton;

    public DrillScreen(DrillMenu menu, Inventory inv, Component title) {
        super(menu, inv, title);
        imageWidth = 384;
        imageHeight = 180;
    }

    @Override
    protected void init() {
        super.init();
        dockButton = addRenderableWidget(Button.builder(dockLabel(), b -> {
                    if (minecraft != null && minecraft.gameMode != null)
                        minecraft.gameMode.handleInventoryButtonClick(menu.containerId, DrillMenu.BUTTON_TOGGLE_DOCK);
                })
                .bounds(leftPos + 8, topPos + imageHeight - 28, PANEL - 10, 20)
                .tooltip(Tooltip.create(Component.translatable("oredeposits.gui.dock.help")))
                .build());
    }

    private Component dockLabel() {
        return Component.translatable(menu.flag(DrillMenu.DOCK_MODE) ? "oredeposits.gui.dock.on" : "oredeposits.gui.dock.off");
    }

    @Override
    protected void containerTick() {
        super.containerTick();
        dockButton.setMessage(dockLabel());
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        super.render(g, mouseX, mouseY, partialTick);
        renderTooltip(g, mouseX, mouseY);
    }

    @Override
    protected void renderBg(GuiGraphics g, float partialTick, int mouseX, int mouseY) {
        int x = leftPos, y = topPos;
        g.fill(x, y, x + imageWidth, y + imageHeight, BORDER);
        g.fill(x + 2, y + 2, x + imageWidth - 2, y + imageHeight - 2, FILL);
        g.fill(x + 6, y + 18, x + PANEL, y + imageHeight - 34, INNER);
        // progress bar towards the next block
        int barX = x + 10, barY = y + imageHeight - 41, barW = PANEL - 14;
        g.fill(barX, barY, barX + barW, barY + 4, 0xFF15110E);
        g.fill(barX, barY, barX + barW * menu.get(DrillMenu.PROGRESS) / 100, barY + 4, 0xFF6FD3C4);
        for (var slot : menu.slots) {
            int sx = x + slot.x, sy = y + slot.y;
            g.fill(sx - 1, sy - 1, sx + 17, sy + 17, SLOT_DARK);
            g.fill(sx, sy, sx + 16, sy + 16, SLOT);
        }
    }

    @Override
    protected void renderLabels(GuiGraphics g, int mouseX, int mouseY) {
        g.drawString(font, title, 8, 6, TITLE, false);
        g.drawString(font, Component.translatable("oredeposits.gui.storage"), DrillMenu.SLOTS_X, 8, TITLE, false);
        g.drawString(font, playerInventoryTitle, DrillMenu.SLOTS_X, DrillMenu.INVENTORY_Y - 12, TITLE, false);
        int y = 22;
        for (Component line : lines()) {
            g.drawString(font, line, 10, y, 0xFFFFFFFF, false);
            y += 11;
        }
    }

    private List<Component> lines() {
        List<Component> out = new ArrayList<>();
        DepositDrillBlockEntity.Status status = DepositDrillBlockEntity.Status.values()[
                Math.min(menu.get(DrillMenu.STATUS), DepositDrillBlockEntity.Status.values().length - 1)];
        out.add(Component.translatable("oredeposits.gui.status",
                Component.translatable("oredeposits.drill.status." + status.name().toLowerCase())
                        .withStyle(status == DepositDrillBlockEntity.Status.RUNNING ? ChatFormatting.GREEN : ChatFormatting.GOLD)));
        out.add(Component.translatable("oredeposits.drill.speed",
                aqua(menu.get(DrillMenu.RPM)), aqua(menu.get(DrillMenu.SPEED_PCT))));
        out.add(Component.translatable("oredeposits.gui.stress", aqua(String.format("%,d", menu.stress()))));
        int secX10 = menu.get(DrillMenu.SEC_X10);
        out.add(Component.translatable("oredeposits.drill.rate",
                aqua(secX10 <= 0 ? "-" : String.format("%.1f", secX10 / 10f))));

        int units = menu.units();
        if (units == DepositDrillBlockEntity.UNITS_BOTTOMLESS)
            out.add(Component.translatable("oredeposits.drill.deposit.bottomless").withStyle(ChatFormatting.LIGHT_PURPLE));
        else if (units >= 0 && menu.get(DrillMenu.TIER) > 0)
            out.add(Component.translatable("oredeposits.drill.deposit.units",
                    Component.translatable(DepositTier.byOrdinal(menu.get(DrillMenu.TIER) - 1).translationKey()),
                    aqua("[" + String.format("%,d", units) + " b / " + String.format("%,d", menu.starting()) + " b]")));
        else
            out.add(Component.translatable("oredeposits.gui.deposit.none").withStyle(ChatFormatting.GRAY));

        int bit = menu.get(DrillMenu.BIT);
        out.add(Component.translatable("oredeposits.drill.bit", bit, ModDataComponents.MAX_BIT_USES)
                .withStyle(bit <= 2 ? ChatFormatting.RED : ChatFormatting.WHITE));
        out.add(Component.translatable(menu.flag(DrillMenu.ON_SHIP) ? "oredeposits.gui.ship.yes" : "oredeposits.gui.ship.no"));
        out.add(Component.translatable(menu.flag(DrillMenu.POWERED) ? "oredeposits.gui.redstone.on" : "oredeposits.gui.redstone.off"));
        int auger = menu.get(DrillMenu.AUGER);
        if (auger > 0)
            out.add(Component.translatable(auger == 1 ? "oredeposits.drill.auger.lifting" : "oredeposits.drill.auger.reversed")
                    .withStyle(auger == 1 ? ChatFormatting.GREEN : ChatFormatting.GOLD));
        if (menu.flag(DrillMenu.DOCKED))
            out.add(Component.translatable("oredeposits.gui.docked").withStyle(ChatFormatting.GREEN));
        return out;
    }

    private static MutableComponent aqua(Object o) {
        return Component.literal(String.valueOf(o)).withStyle(ChatFormatting.AQUA);
    }
}
