package io.github.prioritize.oredeposits.gametest;

import io.github.prioritize.oredeposits.OreDepositsMod;
import io.github.prioritize.oredeposits.mineral.Mineral;
import io.github.prioritize.oredeposits.registry.ModBlocks;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Runs only when Create Simulated / Aeronautics is loaded ({@code ./gradlew runGameTestServer -PwithAeronautics}).
 * Assembles a little ship that sits on deposits, the same way the Physics Assembler does, and checks the deposits
 * stay in the world.
 */
@GameTestHolder(OreDepositsMod.MOD_ID)
@PrefixGameTestTemplate(false)
public class SableGameTests {
    @GameTest(template = "empty", timeoutTicks = 100)
    public static void shipAssemblyLeavesDepositsBehind(GameTestHelper h) {
        if (!ModList.get().isLoaded("simulated")) {
            h.succeed();
            return;
        }
        BlockPos finite = new BlockPos(1, 1, 1), bottomless = new BlockPos(2, 1, 1);
        h.setBlock(finite, ModBlocks.DEPOSITS.get(Mineral.IRON).get());
        h.setBlock(bottomless, ModBlocks.BOTTOMLESS_DEPOSITS.get(Mineral.GOLD).get());
        for (int x = 0; x <= 3; x++)
            h.setBlock(new BlockPos(x, 2, 1), Blocks.OAK_PLANKS);
        // super glue over the planks and the deposits, so assembly would take the deposits if it were allowed to
        var glue = new com.simibubi.create.content.contraptions.glue.SuperGlueEntity(h.getLevel(),
                new net.minecraft.world.phys.AABB(h.absolutePos(new BlockPos(0, 1, 1)).getCenter(),
                        h.absolutePos(new BlockPos(3, 2, 1)).getCenter()).inflate(0.5));
        h.getLevel().addFreshEntity(glue);
        BlockPos start = h.absolutePos(new BlockPos(1, 2, 1)), anchor = h.absolutePos(new BlockPos(1, 3, 1));
        Object result;
        try {
            result = Class.forName("dev.simulated_team.simulated.util.SimAssemblyHelper")
                    .getMethod("assembleFromSingleBlock", Level.class, BlockPos.class, BlockPos.class, boolean.class, boolean.class)
                    .invoke(null, h.getLevel(), anchor, start, false, false); // (anchor, first block, ...)
        } catch (ReflectiveOperationException e) {
            Throwable cause = e.getCause() != null ? e.getCause() : e;
            h.fail("assembly failed: " + cause);
            return;
        }
        com.mojang.logging.LogUtils.getLogger().info("assembly result: {}", result);
        h.runAfterDelay(5, () -> {
            for (int x = 0; x <= 3; x++)
                h.assertBlockPresent(Blocks.AIR, new BlockPos(x, 2, 1)); // all glued planks went onto the ship
            h.assertBlockPresent(ModBlocks.DEPOSITS.get(Mineral.IRON).get(), finite);
            h.assertBlockPresent(ModBlocks.BOTTOMLESS_DEPOSITS.get(Mineral.GOLD).get(), bottomless);
            h.succeed();
        });
    }
}
