package io.github.prioritize.oredeposits.gametest;

import io.github.prioritize.oredeposits.OreDepositsMod;
import io.github.prioritize.oredeposits.deposit.DepositBlockEntity;
import io.github.prioritize.oredeposits.deposit.DepositTier;
import io.github.prioritize.oredeposits.drill.DepositDrillBlock;
import io.github.prioritize.oredeposits.drill.DepositDrillBlockEntity;
import io.github.prioritize.oredeposits.mineral.Mineral;
import io.github.prioritize.oredeposits.registry.ModBlocks;
import io.github.prioritize.oredeposits.registry.ModItems;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import com.simibubi.create.content.kinetics.base.DirectionalKineticBlock;
import com.simibubi.create.content.kinetics.motor.CreativeMotorBlockEntity;
import io.github.prioritize.oredeposits.deposit.BottomlessDepositBlock;
import io.github.prioritize.oredeposits.registry.ModDataComponents;
import io.github.prioritize.oredeposits.worldgen.BottomlessPlacer;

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
        buildRig(h, deposit, withChest, 256);
    }

    private static void buildRig(GameTestHelper h, Block deposit, boolean withChest, int rpm) {
        h.setBlock(DEPOSIT, deposit);
        h.setBlock(DRILL, ModBlocks.DEPOSIT_DRILL.get().defaultBlockState()
                .setValue(DirectionalKineticBlock.FACING, Direction.DOWN));
        h.setBlock(MOTOR, BuiltInRegistries.BLOCK.get(ResourceLocation.fromNamespaceAndPath("create", "creative_motor")).defaultBlockState()
                .setValue(DirectionalKineticBlock.FACING, Direction.DOWN));
        CreativeMotorBlockEntity motor = h.getBlockEntity(MOTOR);
        motor.generatedSpeed.setValue(rpm);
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

    private static void fillStorage(DepositDrillBlockEntity drill) {
        for (int i = 0; i < drill.getStorage().getSlots(); i++)
            drill.getStorage().setStackInSlot(i, new ItemStack(Items.DIRT, 64));
    }

    /** Without a container next to it the drill keeps what it digs in its own storage, which others can only take from. */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void drillStoresWithoutContainer(GameTestHelper h) {
        buildRig(h, ModBlocks.DEPOSITS.get(Mineral.QUARTZ).get(), false);
        h.succeedWhen(() -> {
            DepositDrillBlockEntity drill = h.getBlockEntity(DRILL);
            h.assertTrue(drill.getStorage().itemCount() >= 3, "expected 3 rich cobblestone in the drill");
            h.assertTrue(drill.getStorage().getStackInSlot(0).is(ModItems.RICH_COBBLESTONE.get(Mineral.QUARTZ).get()), "wrong item");
            var handler = h.getLevel().getCapability(net.neoforged.neoforge.capabilities.Capabilities.ItemHandler.BLOCK,
                    h.absolutePos(DRILL), Direction.EAST);
            h.assertTrue(handler != null && handler.getSlots() == 27, "the drill should offer 27 slots");
            h.assertTrue(handler.insertItem(5, new ItemStack(Items.DIRT), true).getCount() == 1, "nothing may be put in");
            h.assertTrue(handler.extractItem(0, 1, true).getCount() == 1, "its items should be takeable");
        });
    }

    @GameTest(template = "empty", timeoutTicks = 120)
    public static void fullStoragePausesWithoutConsuming(GameTestHelper h) {
        buildRig(h, ModBlocks.DEPOSITS.get(Mineral.COPPER).get(), false);
        fillStorage(h.getBlockEntity(DRILL));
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

    /** The storage survives saving, and its items drop when the drill is broken. */
    @GameTest(template = "empty", timeoutTicks = 40)
    public static void storageSavesAndDrops(GameTestHelper h) {
        buildRig(h, Blocks.STONE, false);
        DepositDrillBlockEntity drill = h.getBlockEntity(DRILL);
        drill.getStorage().setStackInSlot(4, new ItemStack(Items.EMERALD, 7));
        var registries = h.getLevel().registryAccess();
        var tag = drill.saveWithoutMetadata(registries);
        drill.getStorage().setStackInSlot(4, ItemStack.EMPTY);
        drill.loadWithComponents(tag, registries);
        h.assertTrue(drill.getStorage().getStackInSlot(4).getCount() == 7, "storage not saved");
        h.destroyBlock(DRILL);
        h.succeedWhen(() -> h.assertItemEntityCountIs(Items.EMERALD, DRILL, 2, 7));
    }

    /** Create Simulated's auger on top passes power down and takes the ore out of the drill, if it turns the right way. */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void augerPowersAndEmptiesTheDrill(GameTestHelper h) {
        if (!net.neoforged.fml.ModList.get().isLoaded("simulated")) {
            h.succeed();
            return;
        }
        auger(h, DEPOSIT.west(), 256);
        auger(h, DEPOSIT.east(2), -256);
        h.runAfterDelay(160, () -> {
            DepositDrillBlockEntity up = h.getBlockEntity(DRILL.west()), down = h.getBlockEntity(DRILL.east(2));
            if (up.getAuger() != DepositDrillBlockEntity.Auger.LIFTING) {
                var t = up;
                up = down;
                down = t;
            }
            h.assertTrue(up.getAuger() == DepositDrillBlockEntity.Auger.LIFTING, "no auger lifts: " + up.getAuger());
            h.assertTrue(down.getAuger() == DepositDrillBlockEntity.Auger.REVERSED, "other auger: " + down.getAuger());
            h.assertTrue(up.isRunning() && down.isRunning(), "augers should power the drills");
            h.assertTrue(up.getStorage().itemCount() <= 1, "lifted drill still holds " + up.getStorage().itemCount());
            h.assertTrue(down.getStorage().itemCount() > 1, "the other drill should fill up");
            h.succeed();
        });
    }

    private static Block block(String mod, String id) {
        return BuiltInRegistries.BLOCK.get(ResourceLocation.fromNamespaceAndPath(mod, id));
    }

    private static void auger(GameTestHelper h, BlockPos deposit, int rpm) {
        h.setBlock(deposit, ModBlocks.DEPOSITS.get(Mineral.IRON).get());
        h.setBlock(deposit.above(), ModBlocks.DEPOSIT_DRILL.get().defaultBlockState()
                .setValue(DirectionalKineticBlock.FACING, Direction.DOWN));
        for (int y = 2; y <= 3; y++)
            h.setBlock(deposit.above(y), block("simulated", "auger_shaft").defaultBlockState()
                    .setValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.AXIS, Direction.Axis.Y));
        h.setBlock(deposit.above(4), block("create", "creative_motor").defaultBlockState()
                .setValue(DirectionalKineticBlock.FACING, Direction.DOWN));
        CreativeMotorBlockEntity motor = h.getBlockEntity(deposit.above(4));
        motor.generatedSpeed.setValue(rpm);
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
        h.assertTrue(DepositTier.SMALL.amount() == 128 && DepositTier.MODERATE.amount() == 256
                && DepositTier.LARGE.amount() == 512 && DepositTier.GIGANTIC.amount() == 768, "tier defaults changed");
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

    /** Half the full-speed RPM drills at half speed. */
    @GameTest(template = "empty", timeoutTicks = 100)
    public static void speedScalesWithRpm(GameTestHelper h) {
        buildRig(h, ModBlocks.DEPOSITS.get(Mineral.IRON).get(), true, 128);
        h.succeedWhen(() -> {
            DepositDrillBlockEntity drill = h.getBlockEntity(DRILL);
            h.assertTrue(Math.abs(drill.speedFactor() - 0.5f) < 0.01f, "speed factor " + drill.speedFactor());
            h.assertTrue(Math.abs(drill.secondsPerBlock() - 2f) < 0.05f, "seconds per block " + drill.secondsPerBlock());
        });
    }

    /** Each time a drill is mined its bit loses one use; the last one leaves an incomplete drill. */
    @GameTest(template = "empty")
    public static void minedDrillWearsItsBit(GameTestHelper h) {
        ItemStack fresh = new ItemStack(ModItems.DEPOSIT_DRILL.get());
        h.assertTrue(fresh.getOrDefault(ModDataComponents.BIT_USES.get(), 0) == 8, "a new drill should be 8/8");
        ItemStack once = DepositDrillBlock.wornDrop(8);
        h.assertTrue(once.is(ModItems.DEPOSIT_DRILL.get()) && once.get(ModDataComponents.BIT_USES.get()) == 7, "8/8 -> 7/8");
        h.assertTrue(DepositDrillBlock.wornDrop(1).is(ModItems.INCOMPLETE_DRILL.get()), "1/8 -> incomplete drill");

        h.setBlock(DRILL, ModBlocks.DEPOSIT_DRILL.get().defaultBlockState()
                .setValue(DirectionalKineticBlock.FACING, Direction.DOWN));
        DepositDrillBlockEntity drill = h.getBlockEntity(DRILL);
        drill.setBitUses(5);
        var drops = Block.getDrops(h.getBlockState(DRILL), h.getLevel(), h.absolutePos(DRILL), drill);
        h.assertTrue(drops.size() == 1 && drops.get(0).get(ModDataComponents.BIT_USES.get()) == 4,
                "mining a 5/8 drill should drop a 4/8 drill, got " + drops);
        h.succeed();
    }

    /** A bottomless deposit on bedrock replaces it (bedrock palette), but never the bottom layer. */
    @GameTest(template = "empty")
    public static void bottomlessDepositReplacesBedrockAboveTheFloor(GameTestHelper h) {
        var level = h.getLevel();
        BlockPos col = h.absolutePos(DEPOSIT).offset(6, 0, 6);
        int bottom = level.getMinBuildHeight();
        BlockPos floor = new BlockPos(col.getX(), bottom, col.getZ()), above = floor.above();
        level.setBlock(floor, Blocks.BEDROCK.defaultBlockState(), Block.UPDATE_CLIENTS);
        level.setBlock(above, Blocks.BEDROCK.defaultBlockState(), Block.UPDATE_CLIENTS);
        h.assertTrue(!BottomlessPlacer.place(level, floor, Mineral.ZINC, BottomlessDepositBlock.Palette.BLACKSTONE),
                "the bottom layer must not be replaced");
        h.assertTrue(level.getBlockState(floor).is(Blocks.BEDROCK), "bottom layer replaced");
        h.assertTrue(BottomlessPlacer.place(level, above, Mineral.ZINC, BottomlessDepositBlock.Palette.BLACKSTONE), "not placed");
        var state = level.getBlockState(above);
        h.assertTrue(state.is(ModBlocks.BOTTOMLESS_DEPOSITS.get(Mineral.ZINC).get())
                        && state.getValue(BottomlessDepositBlock.PALETTE) == BottomlessDepositBlock.Palette.BEDROCK,
                "bedrock above the bottom should become a bedrock-palette deposit, got " + state);
        h.succeed();
    }
}
