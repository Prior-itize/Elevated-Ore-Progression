package io.github.prioritize.oredeposits.compat;

import org.jetbrains.annotations.Nullable;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.neoforged.fml.ModList;

/**
 * Optional support for Sable sub-levels (the physics ships of Create Aeronautics). Nothing here touches a Sable
 * class unless Sable is loaded; the real calls are in {@link SableHooks}.
 */
public final class SableCompat {
    private static final boolean LOADED = ModList.get() != null && ModList.get().isLoaded("sable");

    private SableCompat() {}

    public static boolean loaded() {
        return LOADED;
    }

    /** True if {@code pos} is a block of a Sable sub-level (a ship). */
    public static boolean onShip(Level level, BlockPos pos) {
        return LOADED && SableHooks.onShip(level, pos);
    }

    /**
     * The world block that the face of the block at {@code pos} pointing {@code facing} touches. For a block on
     * a ship that is the world block just past the face in world space; otherwise simply the neighbour.
     */
    public static BlockPos touchedBlock(Level level, BlockPos pos, Direction facing) {
        if (LOADED) {
            BlockPos p = SableHooks.touchedWorldBlock(level, pos, facing);
            if (p != null)
                return p;
        }
        return pos.relative(facing);
    }

    /** Squared distance between a player's eye and a block, counting the block's ship transform. */
    public static double distanceSqr(Level level, Vec3 eye, BlockPos pos) {
        Vec3 centre = Vec3.atCenterOf(pos);
        if (LOADED)
            return SableHooks.distanceSqr(level, eye, centre);
        return eye.distanceToSqr(centre);
    }

    /** Locks the ship that holds {@code drillPos} to the world at its current pose. Returns a handle or null. */
    @Nullable
    public static Object dock(Level level, BlockPos drillPos, Direction facing) {
        return LOADED ? SableHooks.dock(level, drillPos, facing) : null;
    }

    public static void undock(@Nullable Object handle) {
        if (LOADED && handle != null)
            SableHooks.undock(handle);
    }

    public static boolean isDocked(@Nullable Object handle) {
        return LOADED && handle != null && SableHooks.isValid(handle);
    }
}
