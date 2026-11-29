package io.github.prioritize.oredeposits.compat;

import org.jetbrains.annotations.Nullable;
import org.joml.Quaterniond;
import org.joml.Vector3d;

import dev.ryanhcode.sable.Sable;
import dev.ryanhcode.sable.api.physics.constraint.FixedConstraintConfiguration;
import dev.ryanhcode.sable.api.physics.constraint.FixedConstraintHandle;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import dev.ryanhcode.sable.sublevel.SubLevel;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** Calls into Sable. Only loaded through {@link SableCompat} when Sable is present. */
final class SableHooks {
    private SableHooks() {}

    static boolean onShip(Level level, BlockPos pos) {
        return Sable.HELPER.getContaining(level, pos) != null;
    }

    /** Local point just outside the given face, in the ship's (plot) coordinates. */
    private static Vector3d facePoint(BlockPos pos, Direction facing, double past) {
        return new Vector3d(pos.getX() + 0.5 + facing.getStepX() * (0.5 + past),
                pos.getY() + 0.5 + facing.getStepY() * (0.5 + past),
                pos.getZ() + 0.5 + facing.getStepZ() * (0.5 + past));
    }

    @Nullable
    static BlockPos touchedWorldBlock(Level level, BlockPos pos, Direction facing) {
        SubLevel ship = Sable.HELPER.getContaining(level, pos);
        if (ship == null)
            return null;
        Vector3d world = ship.logicalPose().transformPosition(facePoint(pos, facing, 0.2), new Vector3d());
        return BlockPos.containing(world.x, world.y, world.z);
    }

    static double distanceSqr(Level level, Vec3 eye, Vec3 point) {
        return Sable.HELPER.distanceSquaredWithSubLevels(level, eye, point);
    }

    @Nullable
    static Object dock(Level level, BlockPos drillPos, Direction facing) {
        if (!(level instanceof ServerLevel server))
            return null;
        if (!(Sable.HELPER.getContaining(level, drillPos) instanceof ServerSubLevel ship))
            return null;
        // Anchor at the drill head's tip: its point on the ship and the same point in the world, with the ship's
        // current orientation, so docking holds the ship exactly where it is.
        Vector3d local = facePoint(drillPos, facing, 0.0);
        Vector3d world = ship.logicalPose().transformPosition(local, new Vector3d());
        Quaterniond orientation = new Quaterniond(ship.logicalPose().orientation());
        var config = new FixedConstraintConfiguration(local, world, orientation);
        var container = SubLevelContainer.getContainer(server);
        if (container == null)
            return null;
        return container.physicsSystem().getPipeline().addConstraint(ship, null, config);
    }

    static void undock(Object handle) {
        if (handle instanceof FixedConstraintHandle h && h.isValid())
            h.remove();
    }

    static boolean isValid(Object handle) {
        return handle instanceof FixedConstraintHandle h && h.isValid();
    }
}
