package io.github.prioritize.oredeposits.registry;

import io.github.prioritize.oredeposits.OreDepositsMod;
import io.github.prioritize.oredeposits.drill.DrillMenu;

import net.minecraft.core.registries.Registries;
import net.minecraft.world.flag.FeatureFlags;
import net.minecraft.world.inventory.MenuType;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModMenus {
    public static final DeferredRegister<MenuType<?>> MENUS = DeferredRegister.create(Registries.MENU, OreDepositsMod.MOD_ID);

    public static final DeferredHolder<MenuType<?>, MenuType<DrillMenu>> DRILL =
            MENUS.register("deposit_drill", () -> new MenuType<>(DrillMenu::new, FeatureFlags.VANILLA_SET));

    private ModMenus() {}
}
