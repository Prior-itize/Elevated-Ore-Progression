package io.github.prioritize.oredeposits.registry;

import io.github.prioritize.oredeposits.OreDepositsMod;
import io.github.prioritize.oredeposits.compat.RadarCompat;
import io.github.prioritize.oredeposits.mineral.Mineral;

import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.CreativeModeTab;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModCreativeTabs {
    public static final DeferredRegister<CreativeModeTab> TABS =
            DeferredRegister.create(Registries.CREATIVE_MODE_TAB, OreDepositsMod.MOD_ID);

    public static final DeferredHolder<CreativeModeTab, CreativeModeTab> MAIN = TABS.register("main",
            () -> CreativeModeTab.builder()
                    .title(Component.translatable("itemGroup." + OreDepositsMod.MOD_ID))
                    .icon(() -> ModItems.DEPOSIT_DRILL.get().getDefaultInstance())
                    .displayItems((params, output) -> {
                        output.accept(ModItems.DEPOSIT_DRILL.get());
                        output.accept(ModItems.INCOMPLETE_DRILL.get());
                        output.accept(ModItems.DEPOSIT_SCANNER.get());
                        if (RadarCompat.plateItem != null)
                            output.accept(RadarCompat.plateItem.get());
                        output.accept(ModItems.DRILL_CORE.get());
                        output.accept(ModItems.DIAMOND_DRILL_BIT.get());
                        for (Mineral m : Mineral.values()) output.accept(ModItems.DEPOSIT_ITEMS.get(m).get());
                        for (Mineral m : Mineral.values()) output.accept(ModItems.BOTTOMLESS_DEPOSIT_ITEMS.get(m).get());
                        for (Mineral m : Mineral.values()) output.accept(ModItems.RICH_COBBLESTONE.get(m).get());
                    })
                    .build());

    private ModCreativeTabs() {}
}
