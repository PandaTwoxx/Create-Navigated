package com.panda.createnavigated.blockentity;

import com.panda.createnavigated.ModMenus;
import com.panda.createnavigated.block.CameraSensorBlock;
import com.panda.createnavigated.menu.CameraSensorMenu;
import com.panda.createnavigated.route.nav.SablePoseHelper;
import com.panda.createnavigated.route.nav.SablePoseHelper.WorldPose;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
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
 * Camera Sensor scanning a configurable up-to-10x10 region in front of FACING,
 * with solid-block & floor occlusion checks, pushing seen blocks to a linked
 * OnboardNavControllerBlockEntity's Storage Disk (Issue #7).
 */
public class CameraSensorBlockEntity extends BlockEntity implements MenuProvider {

    private int width = 5;           // 1..10
    private int height = 5;          // 1..10
    private int depth = 8;           // 1..10
    private int lateralOffset = 0;   // -5..5
    private int verticalOffset = 0;  // -5..5
    private boolean floorOcclusion = true;
    private int scanIntervalTicks = 20;

    private @Nullable BlockPos linkedControllerPos;
    private int tickCounter = 0;

    public CameraSensorBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    public int getWidth() { return width; }
    public int getHeight() { return height; }
    public int getDepth() { return depth; }
    public int getLateralOffset() { return lateralOffset; }
    public int getVerticalOffset() { return verticalOffset; }
    public boolean isFloorOcclusion() { return floorOcclusion; }
    public int getScanIntervalTicks() { return scanIntervalTicks; }
    public @Nullable BlockPos getLinkedControllerPos() { return linkedControllerPos; }

    public void setLinkedControllerPos(@Nullable BlockPos pos) {
        this.linkedControllerPos = pos == null ? null : pos.immutable();
        syncToClient();
    }

    public void applyConfig(int width, int height, int depth, int lateralOffset, int verticalOffset, boolean floorOcclusion, int scanIntervalTicks) {
        this.width = clamp(width, 1, 10);
        this.height = clamp(height, 1, 10);
        this.depth = clamp(depth, 1, 10);
        this.lateralOffset = clamp(lateralOffset, -5, 5);
        this.verticalOffset = clamp(verticalOffset, -5, 5);
        this.floorOcclusion = floorOcclusion;
        this.scanIntervalTicks = clamp(scanIntervalTicks, 5, 200);
        syncToClient();
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, CameraSensorBlockEntity be) {
        if (!(level instanceof ServerLevel serverLevel)) return;
        be.tickCounter++;
        if (be.tickCounter < be.scanIntervalTicks) return;
        be.tickCounter = 0;
        be.performScan(serverLevel, state);
    }

    private void performScan(ServerLevel serverLevel, BlockState state) {
        if (linkedControllerPos == null) return;
        BlockEntity raw = serverLevel.getBlockEntity(linkedControllerPos);
        if (!(raw instanceof OnboardNavControllerBlockEntity controller)) return;

        WorldPose wp = SablePoseHelper.resolveWorldPose(serverLevel, worldPosition, state, CameraSensorBlock.FACING);
        int halfW = width / 2;
        int halfH = height / 2;
        Vec3 origin = wp.position();
        BlockPos originBlock = BlockPos.containing(origin);

        for (int d = 1; d <= depth; d++) {
            for (int w = -halfW; w < -halfW + width; w++) {
                for (int h = -halfH; h < -halfH + height; h++) {
                    Vec3 targetVec = origin
                            .add(wp.forward().scale(d))
                            .add(wp.right().scale(w + lateralOffset))
                            .add(wp.up().scale(h + verticalOffset));
                    BlockPos target = BlockPos.containing(targetVec);

                    if (floorOcclusion && target.getY() < originBlock.getY() - 1) {
                        continue;
                    }
                    if (!serverLevel.isLoaded(target)) continue;

                    BlockState bs = serverLevel.getBlockState(target);
                    if (bs.isAir()) continue;

                    if (isOccluded(serverLevel, origin, originBlock, target)) {
                        continue;
                    }

                    ResourceLocation id = BuiltInRegistries.BLOCK.getKey(bs.getBlock());
                    boolean solid = !bs.getCollisionShape(serverLevel, target).isEmpty();
                    controller.recordSeenBlock(serverLevel, target, id, solid);
                }
            }
        }
    }

    /**
     * Lightweight stepped line-of-sight check so the camera cannot see through solid walls or floor.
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
        tag.putInt("Width", width);
        tag.putInt("Height", height);
        tag.putInt("Depth", depth);
        tag.putInt("LateralOffset", lateralOffset);
        tag.putInt("VerticalOffset", verticalOffset);
        tag.putBoolean("FloorOcclusion", floorOcclusion);
        tag.putInt("ScanInterval", scanIntervalTicks);
        if (linkedControllerPos != null) {
            tag.putLong("LinkedController", linkedControllerPos.asLong());
        }
    }

    @Override
    protected void loadAdditional(@NotNull CompoundTag tag, HolderLookup.@NotNull Provider registries) {
        super.loadAdditional(tag, registries);
        width = tag.contains("Width") ? clamp(tag.getInt("Width"), 1, 10) : 5;
        height = tag.contains("Height") ? clamp(tag.getInt("Height"), 1, 10) : 5;
        depth = tag.contains("Depth") ? clamp(tag.getInt("Depth"), 1, 10) : 8;
        lateralOffset = clamp(tag.getInt("LateralOffset"), -5, 5);
        verticalOffset = clamp(tag.getInt("VerticalOffset"), -5, 5);
        floorOcclusion = !tag.contains("FloorOcclusion") || tag.getBoolean("FloorOcclusion");
        scanIntervalTicks = tag.contains("ScanInterval") ? clamp(tag.getInt("ScanInterval"), 5, 200) : 20;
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
        return Component.translatable("block.createnavigated.camera_sensor");
    }

    @Override
    public @Nullable AbstractContainerMenu createMenu(int id, @NotNull Inventory inv, @NotNull Player player) {
        return new CameraSensorMenu(ModMenus.CAMERA_SENSOR.get(), id, inv, this);
    }
}
