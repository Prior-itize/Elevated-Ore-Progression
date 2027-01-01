package io.github.prioritize.oredeposits.control;

import java.util.List;

import io.github.prioritize.oredeposits.Config;
import io.github.prioritize.oredeposits.OreDepositsMod;

import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/** What counts as a core metal, and which sources of it are renewable. */
public final class MetalFarming {
    /** Nuggets, ingots, raw and crushed ores and storage blocks of iron, gold, copper, zinc and brass. */
    public static final TagKey<Item> CORE_METALS = TagKey.create(Registries.ITEM, OreDepositsMod.id("core_metals"));

    /**
     * Recipes that turn renewable things into metal: washing gravel (from cobblestone), red sand (from granite) and
     * soul sand (from sand), and melting gear, which mobs drop and villagers sell. Crushing tuff, crimsite, ochrum,
     * asurine and veridium is not here because those stones can only be dug up.
     */
    public static final List<String> DEFAULT_RECIPES = List.of(
            "create:splashing/gravel", "create:splashing/red_sand", "create:splashing/soul_sand",
            "minecraft:iron_nugget_from_smelting", "minecraft:iron_nugget_from_blasting",
            "minecraft:gold_nugget_from_smelting", "minecraft:gold_nugget_from_blasting");

    private MetalFarming() {}

    public static boolean isCoreMetal(ItemStack stack) {
        return stack.is(CORE_METALS);
    }

    /** Mob drops, and piglin bartering, fishing and gifts. Chests, pots and ores are finite, so they are not touched. */
    public static boolean isRenewableLoot(ResourceLocation lootTable) {
        return Config.get(Config.DISABLE_METAL_FARMING)
                && (lootTable.getPath().startsWith("entities/") || lootTable.getPath().startsWith("gameplay/"));
    }
}
