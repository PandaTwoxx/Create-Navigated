package com.panda.createnavigated.blockentity;

import com.panda.createnavigated.ModMenus;
import com.panda.createnavigated.block.LidarSensorBlock;
import com.panda.createnavigated.menu.LidarSensorMenu;
import com.panda.createnavigated.route.nav.SablePoseHelper;
import com.panda.createnavigated.route.nav.SablePoseHelper.WorldPose;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.resources.ResourceLocation;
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

/**
 * Lidar Sensor measuring distances to blocks within a configurable up-to-10x10 area
 * around the sensor (relative to FACING), blocked by floors and solid walls, pushing
 * seen blocks to a linked OnboardNavControllerBlockEntity's Storage Disk.
 */
public class LidarSensorBlockEntity extends BlockEntity implements MenuProvider {

    public static final int MAX_SPAN = 10;

    private int front = 5;           // 0..10 (front + back <= 10)
    private int back = 5;            // 0..10
    private int left = 5;            // 0..10 (left + right <= 10)
    private int right = 5;           // 0..10
    private int height = 3;          // 1..10
    private int verticalOffset = 0;  // -5..5
    private boolean floorOcclusion = true;
    private int scanIntervalTicks = 20;

    private @Nullable BlockPos linkedControllerPos;
    private int tickCounter = 0;

    // Last scan telemetry (synced to client for GUI display)
    private double nearestDistance = -1.0;
    private int lastHitCount = 0;

    public LidarSensorBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    public int getFront() { return front; }
    public int getBack() { return back; }
    public int getLeft() { return left; }
    public int getRight() { return right; }
    public int getHeight() { return height; }
    public int getVerticalOffset() { return verticalOffset; }
    public boolean isFloorOcclusion() { return floorOcclusion; }
    public int getScanIntervalTicks() { return scanIntervalTicks; }
    public @Nullable BlockPos getLinkedControllerPos() { return linkedControllerPos; }
    public double getNearestDistance() { return nearestDistance; }
    public int getLastHitCount() { return lastHitCount; }

    public void setLinkedControllerPos(@Nullable BlockPos pos) {
        this.linkedControllerPos = pos == null ? null : pos.immutable();
        syncToClient();
    }

    public void applyConfig(
            int front,
            int back,
            int left,
            int right,
            int height,
            int verticalOffset,
            boolean floorOcclusion,
            int scanIntervalTicks
    ) {
        this.front = clamp(front, 0, MAX_SPAN);
        this.back = clamp(back, 0, MAX_SPAN - this.front);
        this.left = clamp(left, 0, MAX_SPAN);
        this.right = clamp(right, 0, MAX_SPAN - this.left);
        this.height = clamp(height, 1, MAX_SPAN);
        this.verticalOffset = clamp(verticalOffset, -5, 5);
        this.floorOcclusion = floorOcclusion;
        this.scanIntervalTicks = clamp(scanIntervalTicks, 5, 200);
        syncToClient();
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, LidarSensorBlockEntity be) {
        if (!(level instanceof ServerLevel serverLevel)) return;
        be.tickCounter++;
        if (be.tickCounter < be.scanIntervalTicks) return;
        be.tickCounter = 0;
        be.performScan(serverLevel, state);
    }

    private void performScan(ServerLevel serverLevel, BlockState state) {
        OnboardNavControllerBlockEntity controller = null;
        if (linkedControllerPos != null) {
            BlockEntity raw = serverLevel.getBlockEntity(linkedControllerPos);
            if (raw instanceof OnboardNavControllerBlockEntity nav) {
                controller = nav;
            }
        }

        WorldPose wp = SablePoseHelper.resolveWorldPose(serverLevel, worldPosition, state, LidarSensorBlock.FACING);
        Vec3 origin = wp.position();
        BlockPos originBlock = BlockPos.containing(origin);

        double minDist = Double.POSITIVE_INFINITY;
        int hitCount = 0;

        for (int f = -back; f <= front; f++) {
            for (int r = -left; r <= right; r++) {
                if (f == 0 && r == 0) continue;
                for (int h = verticalOffset; h < verticalOffset + height; h++) {
                    Vec3 targetVec = origin
                            .add(wp.forward().scale(f))
                            .add(wp.right().scale(r))
                            .add(wp.up().scale(h));
                    BlockPos target = BlockPos.containing(targetVec);

                    if (target.equals(originBlock) || target.equals(worldPosition)) continue;
                    if (floorOcclusion && target.getY() < originBlock.getY() - 1) {
                        continue;
                    }
                    if (!serverLevel.isLoaded(target)) continue;

                    BlockState bs = serverLevel.getBlockState(target);
                    if (bs.isAir()) continue;

                    if (isOccluded(serverLevel, origin, originBlock, target)) {
                        continue;
                    }

                    boolean solid = !bs.getCollisionShape(serverLevel, target).isEmpty();
                    if (solid) {
                        double dist = Vec3.atCenterOf(target).distanceTo(origin);
                        if (dist < minDist) {
                            minDist = dist;
                        }
                        hitCount++;
                    }

                    if (controller != null) {
                        ResourceLocation id = BuiltInRegistries.BLOCK.getKey(bs.getBlock());
                        controller.recordSeenBlock(serverLevel, target, id, solid);
                    }
                }
            }
        }

        double newNearest = hitCount > 0 ? minDist : -1.0;
        boolean changed = Math.abs(newNearest - this.nearestDistance) > 0.1 || hitCount != this.lastHitCount;
        this.nearestDistance = newNearest;
        this.lastHitCount = hitCount;
        if (changed) {
            syncToClient();
        }
    }

    /**
     * Stepped line-of-sight check preventing lidar rays from passing through solid walls or floor.
     */
    private boolean isOccluded(ServerLevel level, Vec3 origin, BlockPos originBlock, BlockPos target) {
        Vec3 dest = Vec3.atCenterOf(target);
        Vec3 delta = dest.subtract(origin);
        double dist = delta.length();
        if (dist <= 1.2) return false;

        int steps = (int) Math.ceil(dist * 2.0);
        for (int i = 1; i < steps; i++) {
            double t = (double) i / steps;
            BlockPos sample = BlockPos.containing(
                    origin.x + delta.x * t,
                    origin.y + delta.y * t,
                    origin.z + delta.z * t
            );
            if (sample.equals(originBlock) || sample.equals(worldPosition) || sample.equals(target)) continue;
            if (floorOcclusion && sample.getY() < originBlock.getY() - 1) return true;
            if (!level.isLoaded(sample)) return true;
            BlockState bs = level.getBlockState(sample);
            if (!bs.isAir() && !bs.getCollisionShape(level, sample).isEmpty()) {
                return true;
            }
        }
        return false;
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
        tag.putInt("Front", front);
        tag.putInt("Back", back);
        tag.putInt("Left", left);
        tag.putInt("Right", right);
        tag.putInt("Height", height);
        tag.putInt("VerticalOffset", verticalOffset);
        tag.putBoolean("FloorOcclusion", floorOcclusion);
        tag.putInt("ScanInterval", scanIntervalTicks);
        tag.putDouble("NearestDist", nearestDistance);
        tag.putInt("LastHitCount", lastHitCount);
        if (linkedControllerPos != null) {
            tag.putLong("LinkedController", linkedControllerPos.asLong());
        }
    }

    @Override
    protected void loadAdditional(@NotNull CompoundTag tag, HolderLookup.@NotNull Provider registries) {
        super.loadAdditional(tag, registries);
        front = tag.contains("Front") ? clamp(tag.getInt("Front"), 0, MAX_SPAN) : 5;
        back = tag.contains("Back") ? clamp(tag.getInt("Back"), 0, MAX_SPAN - front) : Math.min(5, MAX_SPAN - front);
        left = tag.contains("Left") ? clamp(tag.getInt("Left"), 0, MAX_SPAN) : 5;
        right = tag.contains("Right") ? clamp(tag.getInt("Right"), 0, MAX_SPAN - left) : Math.min(5, MAX_SPAN - left);
        height = tag.contains("Height") ? clamp(tag.getInt("Height"), 1, MAX_SPAN) : 3;
        verticalOffset = clamp(tag.getInt("VerticalOffset"), -5, 5);
        floorOcclusion = !tag.contains("FloorOcclusion") || tag.getBoolean("FloorOcclusion");
        scanIntervalTicks = tag.contains("ScanInterval") ? clamp(tag.getInt("ScanInterval"), 5, 200) : 20;
        nearestDistance = tag.contains("NearestDist") ? tag.getDouble("NearestDist") : -1.0;
        lastHitCount = tag.getInt("LastHitCount");
        linkedControllerPos = tag.contains("LinkedController") ? BlockPos.of(tag.getLong("LinkedController")) : null;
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
        return Component.translatable("block.createnavigated.lidar_sensor");
    }

    @Override
    public @Nullable AbstractContainerMenu createMenu(int id, @NotNull Inventory inv, @NotNull Player player) {
        return new LidarSensorMenu(ModMenus.LIDAR_SENSOR.get(), id, inv, this);
    }
}
