package com.panda.createnavigated.blockentity;

import com.panda.createnavigated.ModMenus;
import com.panda.createnavigated.block.RadarSensorBlock;
import com.panda.createnavigated.menu.RadarSensorMenu;
import com.panda.createnavigated.route.nav.SablePoseHelper;
import com.panda.createnavigated.route.nav.SablePoseHelper.WorldPose;
import dev.ryanhcode.sable.companion.SableCompanion;
import dev.ryanhcode.sable.companion.SubLevelAccess;
import dev.ryanhcode.sable.companion.math.BoundingBox3d;
import dev.ryanhcode.sable.companion.math.BoundingBox3dc;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3d;

import java.util.Optional;
import java.util.UUID;

/**
 * Radar Sensor targeting a Sable sub-level entity within a configurable radius (up to 100 blocks).
 * Acquires the candidate closest to a forward ray extending from the top of the block, then
 * tracks that bound UUID continuously and pushes updates to a linked OnboardNavControllerBlockEntity.
 */
public class RadarSensorBlockEntity extends BlockEntity implements MenuProvider {

    public static final int MIN_RANGE = 10;
    public static final int MAX_RANGE = 100;

    private int range = MAX_RANGE;
    private boolean autoLock = true;
    private int scanIntervalTicks = 5;

    private @Nullable BlockPos linkedControllerPos;
    private @Nullable UUID targetId;
    private String targetName = "";
    private @Nullable Vec3 targetPos;
    private double targetDistance = -1.0;

    private int tickCounter = 0;

    public RadarSensorBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    public int getRange() { return range; }
    public boolean isAutoLock() { return autoLock; }
    public int getScanIntervalTicks() { return scanIntervalTicks; }
    public @Nullable BlockPos getLinkedControllerPos() { return linkedControllerPos; }
    public @Nullable UUID getTargetId() { return targetId; }
    public String getTargetName() { return targetName; }
    public @Nullable Vec3 getTargetPos() { return targetPos; }
    public double getTargetDistance() { return targetDistance; }
    public boolean hasLockedTarget() { return targetId != null && targetPos != null; }

    public void setLinkedControllerPos(@Nullable BlockPos pos) {
        this.linkedControllerPos = pos == null ? null : pos.immutable();
        syncToClient();
    }

    public void applyConfig(int range, boolean autoLock, int scanIntervalTicks) {
        this.range = clamp(range, MIN_RANGE, MAX_RANGE);
        this.autoLock = autoLock;
        this.scanIntervalTicks = clamp(scanIntervalTicks, 1, 40);
        syncToClient();
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, RadarSensorBlockEntity be) {
        if (!(level instanceof ServerLevel serverLevel)) return;
        be.tickCounter++;
        if (be.tickCounter < be.scanIntervalTicks) return;
        be.tickCounter = 0;
        be.updateTracking(serverLevel, state);
    }

    /**
     * Casts a forward ray from the top of the radar block and locks onto the closest
     * Sable sub-level entity within range.
     */
    public void lockTargetNow(ServerLevel serverLevel) {
        WorldPose wp = SablePoseHelper.resolveWorldPose(serverLevel, worldPosition, getBlockState(), RadarSensorBlock.FACING);
        SubLevelAccess best = findBestTargetAlongRay(serverLevel, wp);
        if (best != null) {
            bindTarget(serverLevel, best, wp.position());
        } else {
            clearTarget(serverLevel);
        }
    }

    public void clearTarget(ServerLevel serverLevel) {
        boolean hadTarget = targetId != null || targetPos != null;
        targetId = null;
        targetName = "";
        targetPos = null;
        targetDistance = -1.0;

        OnboardNavControllerBlockEntity controller = getLinkedController(serverLevel);
        if (controller != null) {
            controller.clearRadarTarget(worldPosition);
        }

        if (hadTarget) {
            syncToClient();
        }
    }

    private void updateTracking(ServerLevel serverLevel, BlockState state) {
        WorldPose wp = SablePoseHelper.resolveWorldPose(serverLevel, worldPosition, state, RadarSensorBlock.FACING);
        Vec3 worldOrigin = wp.position();

        if (targetId != null) {
            SubLevelAccess tracked = findSubLevelById(serverLevel, wp, targetId);
            if (tracked != null) {
                Vec3 center = centerOf(tracked.boundingBox());
                double dist = center.distanceTo(worldOrigin);
                if (dist <= range) {
                    applyTrackedSample(serverLevel, tracked, center, dist);
                    return;
                }
            }
            // Target left range or unloaded
            clearTarget(serverLevel);
        }

        if (autoLock) {
            SubLevelAccess acquired = findBestTargetAlongRay(serverLevel, wp);
            if (acquired != null) {
                bindTarget(serverLevel, acquired, worldOrigin);
            }
        }
    }

    private void bindTarget(ServerLevel serverLevel, SubLevelAccess subLevel, Vec3 worldOrigin) {
        Vec3 center = centerOf(subLevel.boundingBox());
        double dist = center.distanceTo(worldOrigin);
        this.targetId = subLevel.getUniqueId();
        applyTrackedSample(serverLevel, subLevel, center, dist);
    }

    private void applyTrackedSample(ServerLevel serverLevel, SubLevelAccess subLevel, Vec3 center, double dist) {
        String resolvedName = formatTargetName(subLevel);
        boolean syncNeeded = targetPos == null
                || Math.abs(dist - targetDistance) > 0.25
                || center.distanceToSqr(targetPos) > 0.25
                || !resolvedName.equals(targetName);

        this.targetName = resolvedName;
        this.targetPos = center;
        this.targetDistance = dist;

        OnboardNavControllerBlockEntity controller = getLinkedController(serverLevel);
        if (controller != null && targetId != null) {
            controller.updateRadarTarget(worldPosition, targetId, targetName, center, serverLevel.getGameTime());
        }

        if (syncNeeded) {
            syncToClient();
        }
    }

    private @Nullable SubLevelAccess findSubLevelById(ServerLevel level, WorldPose wp, UUID id) {
        BoundingBox3d bounds = searchBounds(wp.position(), range);
        UUID ownId = wp.subLevel() != null ? wp.subLevel().getUniqueId() : null;
        for (SubLevelAccess candidate : SableCompanion.INSTANCE.getAllIntersecting(level, bounds)) {
            if (ownId != null && ownId.equals(candidate.getUniqueId())) continue;
            if (id.equals(candidate.getUniqueId())) {
                return candidate;
            }
        }
        return null;
    }

    private @Nullable SubLevelAccess findBestTargetAlongRay(ServerLevel level, WorldPose wp) {
        Vec3 rayOrigin = wp.position().add(wp.up().scale(0.6));
        Vec3 rayDir = wp.forward().lengthSqr() > 1e-6 ? wp.forward().normalize() : new Vec3(0, 0, -1);
        Vec3 rayEnd = rayOrigin.add(rayDir.scale(range));
        BoundingBox3d bounds = searchBounds(wp.position(), range);
        UUID ownId = wp.subLevel() != null ? wp.subLevel().getUniqueId() : null;

        SubLevelAccess best = null;
        double bestPerpDist = Double.POSITIVE_INFINITY;
        double bestAlong = Double.POSITIVE_INFINITY;

        for (SubLevelAccess candidate : SableCompanion.INSTANCE.getAllIntersecting(level, bounds)) {
            if (ownId != null && ownId.equals(candidate.getUniqueId())) continue;

            BoundingBox3dc bb = candidate.boundingBox();
            Vec3 center = centerOf(bb);
            Vec3 delta = center.subtract(rayOrigin);
            double dist = delta.length();
            if (dist > range) continue;

            double perpDist;
            double along;
            Optional<Vec3> directHit = bb.toMojang().clip(rayOrigin, rayEnd);
            if (directHit.isPresent()) {
                perpDist = 0.0;
                along = directHit.get().distanceTo(rayOrigin);
            } else {
                double proj = delta.dot(rayDir);
                if (proj < 0.0) continue; // Only bind candidates in front of the radar ray
                perpDist = Math.sqrt(Math.max(0.0, dist * dist - proj * proj));
                along = proj;
            }

            if (perpDist < bestPerpDist - 1e-4 || (Math.abs(perpDist - bestPerpDist) <= 1e-4 && along < bestAlong)) {
                bestPerpDist = perpDist;
                bestAlong = along;
                best = candidate;
            }
        }

        return best;
    }

    private @Nullable OnboardNavControllerBlockEntity getLinkedController(ServerLevel level) {
        if (linkedControllerPos == null) return null;
        BlockEntity raw = level.getBlockEntity(linkedControllerPos);
        return raw instanceof OnboardNavControllerBlockEntity controller ? controller : null;
    }

    private static BoundingBox3d searchBounds(Vec3 origin, double r) {
        return new BoundingBox3d(
                origin.x - r, origin.y - r, origin.z - r,
                origin.x + r, origin.y + r, origin.z + r
        );
    }

    private static Vec3 centerOf(BoundingBox3dc box) {
        Vector3d c = box.center();
        return new Vec3(c.x, c.y, c.z);
    }

    private static String formatTargetName(SubLevelAccess subLevel) {
        String name = subLevel.getName();
        if (name != null && !name.isBlank()) {
            return name.trim();
        }
        return "SubLevel-" + subLevel.getUniqueId().toString().substring(0, 6);
    }

    @Override
    public void setRemoved() {
        if (level instanceof ServerLevel serverLevel) {
            OnboardNavControllerBlockEntity controller = getLinkedController(serverLevel);
            if (controller != null) {
                controller.clearRadarTarget(worldPosition);
            }
        }
        super.setRemoved();
    }

    private void syncToClient() {
        setChanged();
        if (level != null && !level.isClientSide) {
            BlockState state = getBlockState();
            level.sendBlockUpdated(worldPosition, state, state, Block.UPDATE_ALL);
        }
    }

    private static int clamp(int val, int min, int max) {
        return Math.max(min, Math.min(max, val));
    }

    @Override
    protected void saveAdditional(@NotNull CompoundTag tag, HolderLookup.@NotNull Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putInt("Range", range);
        tag.putBoolean("AutoLock", autoLock);
        tag.putInt("ScanInterval", scanIntervalTicks);
        if (linkedControllerPos != null) {
            tag.putLong("LinkedController", linkedControllerPos.asLong());
        }
        if (targetId != null) {
            tag.putUUID("TargetId", targetId);
        }
        if (!targetName.isEmpty()) {
            tag.putString("TargetName", targetName);
        }
        if (targetPos != null) {
            tag.putDouble("TargetX", targetPos.x);
            tag.putDouble("TargetY", targetPos.y);
            tag.putDouble("TargetZ", targetPos.z);
            tag.putDouble("TargetDist", targetDistance);
        }
    }

    @Override
    protected void loadAdditional(@NotNull CompoundTag tag, HolderLookup.@NotNull Provider registries) {
        super.loadAdditional(tag, registries);
        range = tag.contains("Range") ? clamp(tag.getInt("Range"), MIN_RANGE, MAX_RANGE) : MAX_RANGE;
        autoLock = !tag.contains("AutoLock") || tag.getBoolean("AutoLock");
        scanIntervalTicks = tag.contains("ScanInterval") ? clamp(tag.getInt("ScanInterval"), 1, 40) : 5;
        linkedControllerPos = tag.contains("LinkedController") ? BlockPos.of(tag.getLong("LinkedController")) : null;
        targetId = tag.hasUUID("TargetId") ? tag.getUUID("TargetId") : null;
        targetName = tag.getString("TargetName");
        if (tag.contains("TargetX") && tag.contains("TargetY") && tag.contains("TargetZ")) {
            targetPos = new Vec3(tag.getDouble("TargetX"), tag.getDouble("TargetY"), tag.getDouble("TargetZ"));
            targetDistance = tag.contains("TargetDist") ? tag.getDouble("TargetDist") : -1.0;
        } else {
            targetPos = null;
            targetDistance = -1.0;
        }
    }

    @Override
    public @NotNull CompoundTag getUpdateTag(HolderLookup.@NotNull Provider registries) {
        return saveWithoutMetadata(registries);
    }

    @Override
    public @Nullable Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    @Override
    public @NotNull Component getDisplayName() {
        return Component.translatable("block.createnavigated.radar_sensor");
    }

    @Override
    public @Nullable AbstractContainerMenu createMenu(int id, @NotNull Inventory inv, @NotNull Player player) {
        return new RadarSensorMenu(ModMenus.RADAR_SENSOR.get(), id, inv, this);
    }
}
