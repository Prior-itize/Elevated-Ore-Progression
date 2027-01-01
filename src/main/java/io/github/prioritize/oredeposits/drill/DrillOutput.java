package io.github.prioritize.oredeposits.drill;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.items.IItemHandler;

/**
 * Finds the inventories next to the drill through the NeoForge item handler capability, so
 * vaults, barrels, chests and modded containers all work without hard-coding classes.
 */
public final class DrillOutput {
    private DrillOutput() {}

    /** The output faces: every side except the head (deposit) side and the shaft side. */
    public static Direction[] outputSides(Direction facing) {
        Direction[] result = new Direction[4];
        int i = 0;
        for (Direction d : Direction.values())
            if (d.getAxis() != facing.getAxis())
                result[i++] = d;
        return result;
    }

    /** The inventories touching the four sides of the drill. */
    public static List<IItemHandler> containers(Level level, BlockPos drillPos, Direction facing) {
        List<IItemHandler> out = new ArrayList<>(4);
        for (Direction side : outputSides(facing)) {
            BlockPos target = drillPos.relative(side);
            if (!level.isLoaded(target))
                continue;
            IItemHandler handler = level.getCapability(Capabilities.ItemHandler.BLOCK, target, side.getOpposite());
            if (handler != null)
                out.add(handler);
        }
        return out;
    }

    /** Create Simulated's Auger Shaft and Auger Cog, by id so that mod stays optional. */
    public static boolean isAuger(BlockState state) {
        ResourceLocation id = BuiltInRegistries.BLOCK.getKey(state.getBlock());
        return id.getNamespace().equals("simulated") && (id.getPath().equals("auger_shaft") || id.getPath().equals("auger_cog"));
    }
}
