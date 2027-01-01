package io.github.prioritize.oredeposits.scanner;

import java.util.List;

import io.github.prioritize.oredeposits.Config;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.level.Level;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;

/**
 * Right-click to open a sonar-style radar of the deposits in the chunks around you. While it is held the server sends
 * fresh scans every second ({@link DepositScanner}); the screen is drawn client side.
 */
public class DepositScannerItem extends Item {
    public DepositScannerItem(Properties properties) {
        super(properties.stacksTo(1));
    }

    public static boolean isHolding(Player player) {
        return player.getMainHandItem().getItem() instanceof DepositScannerItem
                || player.getOffhandItem().getItem() instanceof DepositScannerItem;
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (!Config.get(Config.SCANNER_ENABLED))
            return InteractionResultHolder.pass(stack);
        if (player instanceof ServerPlayer sp)
            DepositScanner.sendTo(sp); // first picture straight away
        else if (net.neoforged.fml.loading.FMLEnvironment.dist.isClient())
            io.github.prioritize.oredeposits.scanner.client.ScannerClient.openScreen();
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        if (!Config.get(Config.SHOW_ITEM_TOOLTIPS))
            return;
        tooltip.add(Component.translatable("oredeposits.scanner.tooltip.1",
                Config.get(Config.SCANNER_AREA_CHUNKS), Config.get(Config.SCANNER_AREA_CHUNKS)).withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.translatable("oredeposits.scanner.tooltip.2").withStyle(ChatFormatting.GRAY));
    }
}
