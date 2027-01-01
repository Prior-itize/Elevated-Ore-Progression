package io.github.prioritize.oredeposits.gametest;

import com.simibubi.create.content.contraptions.bearing.MechanicalBearingBlockEntity;
import com.simibubi.create.content.kinetics.base.DirectionalKineticBlock;
import com.simibubi.create.content.kinetics.motor.CreativeMotorBlockEntity;

import io.github.prioritize.oredeposits.OreDepositsMod;
import io.github.prioritize.oredeposits.compat.OilCompat;
import io.github.prioritize.oredeposits.compat.RadarCompat;
import io.github.prioritize.oredeposits.mineral.Mineral;
import io.github.prioritize.oredeposits.registry.ModBlocks;
import io.github.prioritize.oredeposits.worldgen.OilFields;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Checks with Create: Radars and Create: Diesel Generators. They pass without doing anything unless those are loaded
 * ({@code ./gradlew runGameTestServer -PwithRadars -PwithOil}). Their classes are only named in nested classes here,
 * because the test runner reads every method of this one.
 */
@GameTestHolder(OreDepositsMod.MOD_ID)
@PrefixGameTestTemplate(false)
public class CompatGameTests {
    private static Block block(String id) {
        ResourceLocation rl = ResourceLocation.parse(id);
        if (!BuiltInRegistries.BLOCK.containsKey(rl))
            throw new IllegalStateException("no block " + id);
        return BuiltInRegistries.BLOCK.get(rl);
    }

    private static void radar(GameTestHelper h, BlockPos motor, Block plate) {
        h.setBlock(motor, block("create:creative_motor").defaultBlockState().setValue(DirectionalKineticBlock.FACING, Direction.UP));
        CreativeMotorBlockEntity be = h.getBlockEntity(motor);
        be.generatedSpeed.setValue(16);
        h.setBlock(motor.above(), block("create_radar:radar_bearing").defaultBlockState().setValue(BlockStateProperties.FACING, Direction.UP));
        h.setBlock(motor.above(2), block("create_radar:radar_receiver_block").defaultBlockState()
                .setValue(BlockStateProperties.FACING, Direction.NORTH));
        h.setBlock(motor.above(3), plate.defaultBlockState().setValue(BlockStateProperties.FACING, Direction.NORTH));
    }

    private static void assemble(GameTestHelper h, BlockPos bearing) {
        MechanicalBearingBlockEntity be = h.getBlockEntity(bearing);
        be.assemble();
    }

    /** A radar with our plate assembles and finds deposits; one with only normal plates doesn't show any. */
    @GameTest(template = "empty", timeoutTicks = 100)
    public static void geophysicalPlateSeesDeposits(GameTestHelper h) {
        if (!RadarCompat.loaded()) {
            h.succeed();
            return;
        }
        BlockPos ours = new BlockPos(1, 1, 1), normal = new BlockPos(4, 1, 4), deposit = new BlockPos(1, 1, 4);
        h.setBlock(deposit, ModBlocks.DEPOSITS.get(Mineral.REDSTONE).get());
        radar(h, ours, RadarCompat.plate.get());
        radar(h, normal, block("create_radar:radar_plate_block"));
        h.runAfterDelay(20, () -> {
            assemble(h, ours.above());
            assemble(h, normal.above());
        });
        h.runAfterDelay(40, () -> {
            Radars.check(h, ours.above(), deposit, true);
            Radars.check(h, normal.above(), deposit, false);
            h.succeed();
        });
    }

    private static final class Radars {
        static void check(GameTestHelper h, BlockPos bearing, BlockPos deposit, boolean plate) {
            var be = (com.happysg.radar.block.radar.bearing.RadarBearingBlockEntity) h.getLevel().getBlockEntity(h.absolutePos(bearing));
            h.assertTrue(be.isRunning() && be.getDishCount() == 1, "radar not running, plates: " + be.getDishCount());
            BlockPos at = h.absolutePos(bearing), want = h.absolutePos(deposit);
            var scan = io.github.prioritize.oredeposits.compat.radar.GeoRadarServer.scan(h.getLevel(), at, at.getCenter(), be.getRange());
            h.assertTrue(scan.plate() == plate, "plate seen: " + scan.plate());
            boolean found = scan.dots().stream().anyMatch(d -> scan.minX() + d.dx() == want.getX() && scan.minZ() + d.dz() == want.getZ()
                    && d.mineral() == Mineral.REDSTONE.ordinal());
            h.assertTrue(found == plate, "deposit shown: " + found);
            // as after a world reload
            var registries = h.getLevel().registryAccess();
            var reloaded = com.simibubi.create.content.contraptions.Contraption.fromNBT(h.getLevel(),
                    be.getMovedContraption().getContraption().writeNBT(registries, false), false);
            h.assertTrue(io.github.prioritize.oredeposits.compat.radar.GeoRadarServer.hasPlate(reloaded) == plate, "plate lost on reload");
        }
    }

    /** The recipe swap: radar parts with Create: Radars, the old recipe without. */
    @GameTest(template = "empty")
    public static void radarRecipesFollowTheMods(GameTestHelper h) {
        var recipes = h.getLevel().getRecipeManager();
        boolean radars = RadarCompat.loaded();
        h.assertTrue(recipes.byKey(OreDepositsMod.id("deposit_scanner")).isPresent() == radars, "recipe with radar parts");
        h.assertTrue(recipes.byKey(OreDepositsMod.id("geophysical_radar_plate")).isPresent() == radars, "plate recipe");
        h.assertTrue(recipes.byKey(OreDepositsMod.id("deposit_scanner_without_radars")).isPresent() != radars, "fallback recipe");
        h.succeed();
    }

    /** Diesel Generators answers with our oil fields. */
    @GameTest(template = "empty")
    public static void dieselGeneratorsUsesOurOil(GameTestHelper h) {
        if (!OilCompat.loaded()) {
            h.succeed();
            return;
        }
        for (int i = 0; i < 2000; i++) {
            ChunkPos chunk = new ChunkPos(i % 50 - 25, i / 50 - 20);
            int amount = Oil.amount(h, chunk);
            h.assertTrue(amount == 0, "oil near spawn at " + chunk + ": " + amount);
            ChunkPos far = new ChunkPos(chunk.x + 800, chunk.z);
            h.assertTrue(Oil.amount(h, far) == OilFields.amountAt(h.getLevel(), far), "different oil at " + far);
        }
        h.succeed();
    }

    private static final class Oil {
        static int amount(GameTestHelper h, ChunkPos chunk) {
            return com.jesz.createdieselgenerators.world.OilChunksSavedData.load(h.getLevel()).getChunkOilAmount(chunk);
        }
    }
}
