package com.panda.createnavigated.route.nav;

import dev.ryanhcode.sable.companion.SableCompanion;
import dev.ryanhcode.sable.companion.SubLevelAccess;
import dev.ryanhcode.sable.companion.math.Pose3dc;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4d;
import org.joml.Vector3d;

/**
 * Shared Sable Companion 1.6.0 helper for resolving true world-space position,
 * orientation basis vectors, and cross-sub-level distances. Falls back cleanly
 * to standard world coordinates when a block is not inside a Sable sub-level.
 *
 * Note: Confirm the three dev.ryanhcode.sable.companion.* imports in your IDE
 * if your sable-companion 1.6.0 jar uses a different subpackage name.
 */
public final class SablePoseHelper {

    private SablePoseHelper() {}

    public record WorldPose(
            Vec3 position,
            Vec3 forward,
            Vec3 right,
            Vec3 up,
            @Nullable SubLevelAccess subLevel
    ) {
        public boolean isOnSubLevel() {
            return subLevel != null;
        }
    }

    public static double distanceSquared(@Nullable Level level, Vec3 from, BlockPos to) {
        Vec3 target = Vec3.atCenterOf(to);
        if (level == null) {
            return from.distanceToSqr(target);
        }
        return SableCompanion.INSTANCE.distanceSquaredWithSubLevels(level, from, target);
    }

    public static BlockPos projectBlockPos(@Nullable Level level, BlockPos pos) {
        if (level == null) {
            return pos;
        }
        Vec3 projected = SableCompanion.INSTANCE.projectOutOfSubLevel(level, Vec3.atCenterOf(pos));
        return BlockPos.containing(projected);
    }

    public static WorldPose resolveWorldPose(Level level, BlockPos pos, BlockState state, EnumProperty<Direction> facingProp) {
        Direction facing = state.hasProperty(facingProp) ? state.getValue(facingProp) : Direction.NORTH;
        return resolveWithFacing(level, pos, facing);
    }

    public static WorldPose resolveWorldPose(Level level, BlockPos pos, BlockState state, DirectionProperty facingProp) {
        Direction facing = state.hasProperty(facingProp) ? state.getValue(facingProp) : Direction.NORTH;
        return resolveWithFacing(level, pos, facing);
    }

    private static WorldPose resolveWithFacing(Level level, BlockPos pos, Direction facing) {
        Direction rightDir = facing.getClockWise();
        Vec3 localCenter = Vec3.atCenterOf(pos);
        Vec3 localFwd = new Vec3(facing.getStepX(), facing.getStepY(), facing.getStepZ());
        Vec3 localRight = new Vec3(rightDir.getStepX(), rightDir.getStepY(), rightDir.getStepZ());
        Vec3 localUp = new Vec3(0, 1, 0);

        SubLevelAccess subLevel = SableCompanion.INSTANCE.getContaining(level, pos);
        if (subLevel == null) {
            return new WorldPose(localCenter, localFwd, localRight, localUp, null);
        }

        Pose3dc pose = subLevel.logicalPose();
        Vec3 worldCenter = pose.transformPosition(localCenter);

        Matrix4d mat = new Matrix4d();
        pose.bakeIntoMatrix(mat);

        Vector3d f = mat.transformDirection(new Vector3d(localFwd.x, localFwd.y, localFwd.z)).normalize();
        Vector3d r = mat.transformDirection(new Vector3d(localRight.x, localRight.y, localRight.z)).normalize();
        Vector3d u = mat.transformDirection(new Vector3d(localUp.x, localUp.y, localUp.z)).normalize();

        return new WorldPose(
                worldCenter,
                new Vec3(f.x, f.y, f.z),
                new Vec3(r.x, r.y, r.z),
                new Vec3(u.x, u.y, u.z),
                subLevel
        );
    }
}
