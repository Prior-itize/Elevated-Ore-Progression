package io.github.prioritize.oredeposits.registry;

import java.util.EnumMap;
import java.util.Map;

import io.github.prioritize.oredeposits.OreDepositsMod;
import io.github.prioritize.oredeposits.mineral.Mineral;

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

    /**
     * Crafting component for the deposit drill, made by sequenced assembly (like Create's precision mechanism).
     * Called the Bore Mechanism before 0.7.0; the old ids are aliased to these in {@link #registerAliases()}.
     */
    public static final DeferredItem<Item> DRILL_CORE = ITEMS.registerSimpleItem("drill_core");
    public static final DeferredItem<SequencedAssemblyItem> INCOMPLETE_DRILL_CORE =
            ITEMS.registerItem("incomplete_drill_core", SequencedAssemblyItem::new);

    /** The drill's cutting bit: a diamond pressed and cut twice by sequenced assembly. */
    public static final DeferredItem<Item> DIAMOND_DRILL_BIT = ITEMS.registerSimpleItem("diamond_drill_bit");
    public static final DeferredItem<SequencedAssemblyItem> INCOMPLETE_DIAMOND_DRILL_BIT =
            ITEMS.registerItem("incomplete_diamond_drill_bit", SequencedAssemblyItem::new);

    /** Carries its bit's uses left (8/8 when new) in {@link ModDataComponents#BIT_USES}. */
    public static final DeferredItem<BlockItem> DEPOSIT_DRILL = ITEMS.registerItem("deposit_drill",
            props -> new BlockItem(ModBlocks.DEPOSIT_DRILL.get(),
                    props.component(ModDataComponents.BIT_USES.get(), ModDataComponents.MAX_BIT_USES)));
    public static final DeferredItem<BlockItem> INCOMPLETE_DRILL = ITEMS.registerSimpleBlockItem(ModBlocks.INCOMPLETE_DRILL);

    /** Shows a radar of nearby deposits while held. */
    public static final DeferredItem<io.github.prioritize.oredeposits.scanner.DepositScannerItem> DEPOSIT_SCANNER =
            ITEMS.registerItem("deposit_scanner", io.github.prioritize.oredeposits.scanner.DepositScannerItem::new);

    /** Keeps Bore Mechanisms from older worlds: they load as Drill Cores. */
    public static void registerAliases() {
        ITEMS.addAlias(OreDepositsMod.id("bore_mechanism"), OreDepositsMod.id("drill_core"));
        ITEMS.addAlias(OreDepositsMod.id("incomplete_bore_mechanism"), OreDepositsMod.id("incomplete_drill_core"));
    }

    private ModItems() {}
}
