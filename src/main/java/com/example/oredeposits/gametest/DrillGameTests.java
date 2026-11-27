package com.example.oredeposits.gametest;

import com.example.oredeposits.OreDepositsMod;
import com.example.oredeposits.deposit.DepositBlockEntity;
import com.example.oredeposits.deposit.DepositTier;
import com.example.oredeposits.drill.DepositDrillBlock;
import com.example.oredeposits.drill.DepositDrillBlockEntity;
import com.example.oredeposits.mineral.Mineral;
import com.example.oredeposits.registry.ModBlocks;
import com.example.oredeposits.registry.ModItems;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import com.simibubi.create.content.kinetics.base.DirectionalKineticBlock;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Server-side checks for the drill rig. Run with ./gradlew runGameTestServer. */
@GameTestHolder(OreDepositsMod.MOD_ID)
@PrefixGameTestTemplate(false)
public class DrillGameTests {
    private static final BlockPos DEPOSIT = new BlockPos(2, 1, 2);
    private static final BlockPos DRILL = DEPOSIT.above();
    private static final BlockPos MOTOR = DRILL.above();
    private static final BlockPos CHEST = DRILL.east();

    private static void buildRig(GameTestHelper h, Block deposit, boolean withChest) {
        h.setBlock(DEPOSIT, deposit);
        h.setBlock(DRILL, ModBlocks.DEPOSIT_DRILL.get().defaultBlockState()
                .setValue(DirectionalKineticBlock.FACING, Direction.DOWN));
        h.setBlock(MOTOR, BuiltInRegistries.BLOCK.get(ResourceLocation.fromNamespaceAndPath("create", "creative_motor")).defaultBlockState()
                .setValue(DirectionalKineticBlock.FACING, Direction.DOWN));
        if (withChest)
            h.setBlock(CHEST, Blocks.CHEST);
    }

    private static int countInChest(GameTestHelper h, Mineral mineral) {
        ChestBlockEntity chest = h.getBlockEntity(CHEST);
        int n = 0;
        for (int i = 0; i < chest.getContainerSize(); i++) {
            ItemStack s = chest.getItem(i);
            if (s.is(ModItems.RICH_COBBLESTONE.get(mineral).get()))
                n += s.getCount();
        }
        return n;
    }

    @GameTest(template = "empty", timeoutTicks = 200)
    public static void finiteDepositFillsChest(GameTestHelper h) {
        buildRig(h, ModBlocks.DEPOSITS.get(Mineral.IRON).get(), true);
        h.succeedWhen(() -> h.assertTrue(countInChest(h, Mineral.IRON) >= 3, "expected 3 iron-rich cobblestone"));
    }

    @GameTest(template = "empty", timeoutTicks = 300)
    public static void bottomlessDepositNeverDepletes(GameTestHelper h) {
        buildRig(h, ModBlocks.BOTTOMLESS_DEPOSITS.get(Mineral.GOLD).get(), true);
        h.succeedWhen(() -> {
            h.assertTrue(countInChest(h, Mineral.GOLD) >= 2, "expected 2 gold-rich cobblestone");
            h.assertBlockPresent(ModBlocks.BOTTOMLESS_DEPOSITS.get(Mineral.GOLD).get(), DEPOSIT);
        });
    }

    @GameTest(template = "empty", timeoutTicks = 200)
    public static void depletedDepositTurnsToStone(GameTestHelper h) {
        buildRig(h, ModBlocks.DEPOSITS.get(Mineral.ZINC).get(), true);
        DepositBlockEntity be = h.getBlockEntity(DEPOSIT);
        be.setRemaining(2);
        h.succeedWhen(() -> {
            h.assertBlockPresent(Blocks.STONE, DEPOSIT);
            h.assertTrue(countInChest(h, Mineral.ZINC) == 2, "expected exactly 2 zinc-rich cobblestone");
        });
    }

    @GameTest(template = "empty", timeoutTicks = 120)
    public static void noContainerPausesWithoutConsuming(GameTestHelper h) {
        buildRig(h, ModBlocks.DEPOSITS.get(Mineral.COPPER).get(), false);
        DepositBlockEntity be = h.getBlockEntity(DEPOSIT);
        be.setRemaining(5);
        h.runAfterDelay(100, () -> {
            DepositDrillBlockEntity drill = h.getBlockEntity(DRILL);
            h.assertTrue(drill.getStatus() == DepositDrillBlockEntity.Status.OUTPUT_BLOCKED,
                    "expected OUTPUT_BLOCKED, got " + drill.getStatus());
            h.assertTrue(be.getRemaining() == 5, "deposit should not be consumed, remaining " + be.getRemaining());
            h.succeed();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 120)
    public static void unpoweredDrillDoesNothing(GameTestHelper h) {
        h.setBlock(DEPOSIT, ModBlocks.DEPOSITS.get(Mineral.ANDESITE).get());
        h.setBlock(DRILL, ModBlocks.DEPOSIT_DRILL.get().defaultBlockState()
                .setValue(DirectionalKineticBlock.FACING, Direction.DOWN));
        h.setBlock(CHEST, Blocks.CHEST);
        h.runAfterDelay(60, () -> {
            h.assertTrue(countInChest(h, Mineral.ANDESITE) == 0, "unpowered drill produced output");
            DepositDrillBlockEntity drill = h.getBlockEntity(DRILL);
            h.assertTrue(drill.getStatus() == DepositDrillBlockEntity.Status.NO_POWER, "expected NO_POWER, got " + drill.getStatus());
            h.succeed();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 100)
    public static void poweredDrillGlows(GameTestHelper h) {
        buildRig(h, ModBlocks.DEPOSITS.get(Mineral.IRON).get(), true);
        h.setBlock(DEPOSIT.east(4), ModBlocks.DEPOSIT_DRILL.get());
        h.succeedWhen(() -> {
            int lit = h.getBlockState(DRILL).getValue(DepositDrillBlock.LIGHT);
            h.assertTrue(lit > 0, "powered drill should glow");
            h.assertTrue(h.getBlockState(DRILL).getLightEmission(h.getLevel(), h.absolutePos(DRILL)) == lit,
                    "light emission should match the light property");
            h.assertTrue(h.getBlockState(DEPOSIT.east(4)).getValue(DepositDrillBlock.LIGHT) == 0, "unpowered drill should be dark");
            DepositDrillBlockEntity drill = h.getBlockEntity(DRILL);
            h.assertTrue(drill.secondsUntilNext() <= 1, "finite cycle countdown should be at most 1s");
        });
    }

    @GameTest(template = "empty")
    public static void finiteDepositRollsATier(GameTestHelper h) {
        h.setBlock(DEPOSIT, ModBlocks.DEPOSITS.get(Mineral.IRON).get());
        DepositBlockEntity be = h.getBlockEntity(DEPOSIT);
        DepositTier tier = be.getTier();
        h.assertTrue(be.getRemaining() == tier.amount(), "remaining " + be.getRemaining() + " != " + tier + " amount");
        h.assertTrue(DepositTier.SMALL.amount() == 1024 && DepositTier.GIGANTIC.amount() == 12288, "tier defaults changed");
        be.setTier(DepositTier.LARGE);
        h.assertTrue(be.getRemaining() == DepositTier.LARGE.amount(), "setTier did not refill");
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void brokenDepositDropsNothing(GameTestHelper h) {
        for (Mineral m : Mineral.values()) {
            for (Block b : new Block[] {ModBlocks.DEPOSITS.get(m).get(), ModBlocks.BOTTOMLESS_DEPOSITS.get(m).get()}) {
                h.setBlock(DEPOSIT, b);
                BlockState state = h.getBlockState(DEPOSIT);
                var drops = Block.getDrops(state, h.getLevel(), h.absolutePos(DEPOSIT),
                        h.getLevel().getBlockEntity(h.absolutePos(DEPOSIT)), null, new ItemStack(Items.DIAMOND_PICKAXE));
                h.assertTrue(drops.isEmpty(), b + " dropped " + drops);
            }
        }
        h.succeed();
    }
}
