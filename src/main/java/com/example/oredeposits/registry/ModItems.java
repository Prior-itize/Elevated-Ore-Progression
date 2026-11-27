package com.example.oredeposits.registry;

import java.util.EnumMap;
import java.util.Map;

import com.example.oredeposits.OreDepositsMod;
import com.example.oredeposits.mineral.Mineral;

import com.simibubi.create.content.processing.sequenced.SequencedAssemblyItem;

import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModItems {
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(OreDepositsMod.MOD_ID);

    /** {@code <mineral>_rich_cobblestone}: what the drill extracts; crushed by Create into the mineral. */
    public static final Map<Mineral, DeferredItem<BlockItem>> RICH_COBBLESTONE = new EnumMap<>(Mineral.class);
    public static final Map<Mineral, DeferredItem<BlockItem>> DEPOSIT_ITEMS = new EnumMap<>(Mineral.class);
    public static final Map<Mineral, DeferredItem<BlockItem>> BOTTOMLESS_DEPOSIT_ITEMS = new EnumMap<>(Mineral.class);

    static {
        for (Mineral mineral : Mineral.values()) {
            RICH_COBBLESTONE.put(mineral, ITEMS.registerSimpleBlockItem(ModBlocks.RICH_COBBLESTONE.get(mineral)));
            DEPOSIT_ITEMS.put(mineral, ITEMS.registerSimpleBlockItem(ModBlocks.DEPOSITS.get(mineral)));
            BOTTOMLESS_DEPOSIT_ITEMS.put(mineral, ITEMS.registerSimpleBlockItem(ModBlocks.BOTTOMLESS_DEPOSITS.get(mineral)));
        }
    }

    /** Crafting component for the deposit drill, made by sequenced assembly (like Create's precision mechanism). */
    public static final DeferredItem<Item> BORE_MECHANISM = ITEMS.registerSimpleItem("bore_mechanism");
    public static final DeferredItem<SequencedAssemblyItem> INCOMPLETE_BORE_MECHANISM =
            ITEMS.registerItem("incomplete_bore_mechanism", SequencedAssemblyItem::new);

    public static final DeferredItem<BlockItem> DEPOSIT_DRILL = ITEMS.registerSimpleBlockItem(ModBlocks.DEPOSIT_DRILL);

    private ModItems() {}
}
