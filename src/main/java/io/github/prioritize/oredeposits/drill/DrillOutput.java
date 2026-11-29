package io.github.prioritize.oredeposits.drill;

import javax.annotation.Nullable;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemHandlerHelper;

/**
 * Finds an inventory next to the drill and inserts into it through the NeoForge item handler capability, so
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

    /** @return the first adjacent handler that fully accepts {@code stack}, or null if none can. */
    @Nullable
    public static IItemHandler findAccepting(Level level, BlockPos drillPos, Direction facing, ItemStack stack) {
        for (Direction side : outputSides(facing)) {
            BlockPos target = drillPos.relative(side);
            if (!level.isLoaded(target))
                continue;
            IItemHandler handler = level.getCapability(Capabilities.ItemHandler.BLOCK, target, side.getOpposite());
            if (handler == null)
                continue;
            if (ItemHandlerHelper.insertItemStacked(handler, stack.copy(), true).isEmpty())
                return handler;
        }
        return null;
    }

    /** Inserts for real. Call only after {@link #findAccepting} returned this handler in the same tick. */
    public static void insert(IItemHandler handler, ItemStack stack) {
        ItemHandlerHelper.insertItemStacked(handler, stack.copy(), false);
    }
}
