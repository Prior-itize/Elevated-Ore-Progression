package io.github.prioritize.oredeposits.ponder;

import java.util.ArrayList;
import java.util.List;

import io.github.prioritize.oredeposits.OreDepositsMod;
import io.github.prioritize.oredeposits.registry.ModItems;

import net.createmod.ponder.api.registration.PonderPlugin;
import net.createmod.ponder.api.registration.PonderSceneRegistrationHelper;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.ItemLike;

/** Ponder scenes (hold W over an item). Client only; registered from ClientSetup. */
public class OreDepositsPonderPlugin implements PonderPlugin {
    @Override
    public String getModId() {
        return OreDepositsMod.MOD_ID;
    }

    private static ResourceLocation id(ItemLike item) {
        return BuiltInRegistries.ITEM.getKey(item.asItem());
    }

    @Override
    public void registerScenes(PonderSceneRegistrationHelper<ResourceLocation> helper) {
        helper.forComponents(id(ModItems.DRILL_CORE.get()), id(ModItems.INCOMPLETE_DRILL_CORE.get()))
                .addStoryBoard("drill_core", DrillScenes::drillCore);
        helper.forComponents(id(ModItems.DIAMOND_DRILL_BIT.get()), id(ModItems.INCOMPLETE_DIAMOND_DRILL_BIT.get()))
                .addStoryBoard("drill_bit", DrillScenes::drillBit);
        helper.forComponents(id(ModItems.INCOMPLETE_DRILL.get()), id(ModItems.DEPOSIT_DRILL.get()))
                .addStoryBoard("drill_assembly", DrillScenes::assembly);
        helper.forComponents(id(ModItems.DEPOSIT_DRILL.get()))
                .addStoryBoard("drill_usage", DrillScenes::usage)
                .addStoryBoard("drill_docking", DrillScenes::screenAndDocking);

        helper.forComponents(id(ModItems.DEPOSIT_SCANNER.get()))
                .addStoryBoard("deposit_scanner", DrillScenes::scanner);

        List<ResourceLocation> deposits = new ArrayList<>();
        ModItems.DEPOSIT_ITEMS.values().forEach(i -> deposits.add(id(i.get())));
        ModItems.BOTTOMLESS_DEPOSIT_ITEMS.values().forEach(i -> deposits.add(id(i.get())));
        helper.forComponents(deposits)
                .addStoryBoard("deposits", DrillScenes::deposits)
                .addStoryBoard("drill_usage", DrillScenes::usage)
                .addStoryBoard("deposit_scanner", DrillScenes::scanner);
    }
}
