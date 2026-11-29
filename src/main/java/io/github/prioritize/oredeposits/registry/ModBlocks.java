package io.github.prioritize.oredeposits.registry;

import java.util.EnumMap;
import java.util.Map;

import io.github.prioritize.oredeposits.OreDepositsMod;
import io.github.prioritize.oredeposits.deposit.DepositBlock;
import io.github.prioritize.oredeposits.deposit.BottomlessDepositBlock;
import io.github.prioritize.oredeposits.deposit.FiniteDepositBlock;
import io.github.prioritize.oredeposits.drill.IncompleteDrillBlock;
import io.github.prioritize.oredeposits.drill.DepositDrillBlock;
import io.github.prioritize.oredeposits.mineral.Mineral;

import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModBlocks {
    public static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(OreDepositsMod.MOD_ID);

    /** {@code <mineral>_deposit}: finite. */
    public static final Map<Mineral, DeferredBlock<DepositBlock>> DEPOSITS = new EnumMap<>(Mineral.class);
    /** {@code bottomless_<mineral>_deposit}: never depletes, extracts slower. */
    public static final Map<Mineral, DeferredBlock<DepositBlock>> BOTTOMLESS_DEPOSITS = new EnumMap<>(Mineral.class);

    /** {@code <mineral>_rich_cobblestone}: what the drill extracts. Placeable like cobblestone; crushed into the mineral. */
    public static final Map<Mineral, DeferredBlock<Block>> RICH_COBBLESTONE = new EnumMap<>(Mineral.class);

    static {
        for (Mineral mineral : Mineral.values()) {
            RICH_COBBLESTONE.put(mineral, BLOCKS.registerSimpleBlock(mineral.id() + "_rich_cobblestone",
                    BlockBehaviour.Properties.of()
                            .mapColor(MapColor.STONE)
                            .strength(2.0f, 6.0f)
                            .requiresCorrectToolForDrops()
                            .sound(SoundType.STONE)));
            DEPOSITS.put(mineral, BLOCKS.<DepositBlock>register(mineral.id() + "_deposit",
                    () -> new FiniteDepositBlock(mineral, depositProperties(mineral))));
            BOTTOMLESS_DEPOSITS.put(mineral, BLOCKS.<DepositBlock>register("bottomless_" + mineral.id() + "_deposit",
                    () -> new BottomlessDepositBlock(mineral, depositProperties(mineral))));
        }
    }

    public static final DeferredBlock<DepositDrillBlock> DEPOSIT_DRILL = BLOCKS.register("deposit_drill",
            () -> new DepositDrillBlock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.PODZOL)
                    .strength(2.0f)
                    .sound(SoundType.WOOD)
                    .noOcclusion()
                    .pushReaction(PushReaction.NORMAL)));

    /** The drill body before a Diamond Drill Bit is fitted. */
    public static final DeferredBlock<IncompleteDrillBlock> INCOMPLETE_DRILL = BLOCKS.register("incomplete_drill",
            () -> new IncompleteDrillBlock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.PODZOL)
                    .strength(2.0f)
                    .sound(SoundType.WOOD)
                    .noOcclusion()));

    private static BlockBehaviour.Properties depositProperties(Mineral mineral) {
        // Breakable like stone ore, but with empty loot tables nothing drops.
        return BlockBehaviour.Properties.of()
                .mapColor(mineral.mapColor())
                .strength(3.0f, 6.0f)
                .requiresCorrectToolForDrops()
                .sound(SoundType.STONE);
    }

    private ModBlocks() {}
}
