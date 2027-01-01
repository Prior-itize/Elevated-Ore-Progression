package io.github.prioritize.oredeposits.compat;

import javax.annotation.Nullable;

import io.github.prioritize.oredeposits.OreDepositsMod;
import io.github.prioritize.oredeposits.compat.radar.GeoRadarServer;
import io.github.prioritize.oredeposits.compat.radar.GeophysicalRadarPlateBlock;
import io.github.prioritize.oredeposits.registry.ModBlocks;
import io.github.prioritize.oredeposits.registry.ModItems;
import io.github.prioritize.oredeposits.scanner.GeoScan;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.block.Block;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredItem;

/** Optional support for Create: Radars. Everything that names its classes is in {@code compat.radar}. */
public final class RadarCompat {
    public static final String PLATE_ID = "geophysical_radar_plate";

    /** Null without Create: Radars. */
    @Nullable
    public static DeferredBlock<Block> plate;
    @Nullable
    public static DeferredItem<BlockItem> plateItem;

    private RadarCompat() {}

    public static boolean loaded() {
        return ModList.get().isLoaded("create_radar");
    }

    public static void register() {
        if (!loaded())
            return;
        plate = ModBlocks.BLOCKS.register(PLATE_ID, () -> GeophysicalRadarPlateBlock.create());
        plateItem = ModItems.ITEMS.registerItem(PLATE_ID, props -> new BlockItem(plate.get(), props) {
            @Override
            public void appendHoverText(ItemStack stack, Item.TooltipContext ctx,
                                        java.util.List<net.minecraft.network.chat.Component> lines, TooltipFlag flag) {
                super.appendHoverText(stack, ctx, lines, flag);
                for (int i = 1; i <= 2; i++)
                    lines.add(net.minecraft.network.chat.Component.translatable("oredeposits.radar_plate.tooltip." + i)
                            .withStyle(net.minecraft.ChatFormatting.GRAY));
            }
        });
    }

    /** Answers a client that is showing a monitor. */
    public static void answer(ServerPlayer player, GeoScan.Request request) {
        if (!loaded())
            return;
        try {
            GeoRadarServer.answer(player, request);
        } catch (LinkageError e) {
            warn(e);
        }
    }

    private static boolean warned;

    /** Another Create: Radars version with other classes: the radars still work, without our layer on the monitor. */
    public static void warn(Throwable e) {
        if (!warned)
            com.mojang.logging.LogUtils.getLogger().error("[{}] This Create: Radars version isn't supported; deposits won't show on monitors",
                    OreDepositsMod.MOD_ID, e);
        warned = true;
    }
}
