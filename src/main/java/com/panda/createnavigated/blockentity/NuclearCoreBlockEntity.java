package com.panda.createnavigated.blockentity;

import com.panda.createnavigated.block.NuclearCoreBlock;
import com.panda.createnavigated.route.nav.SablePoseHelper;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

public class NuclearCoreBlockEntity extends BlockEntity {
    public static final int DEFAULT_FUSE_TICKS = 80; // 4 seconds countdown
    public static final float EXPLOSION_POWER = 120.0F; // 30 x vanilla TNT (4.0F)

    private boolean critical = false;
    private int fuseTicks = DEFAULT_FUSE_TICKS;

    public NuclearCoreBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    public boolean isCritical() {
        return critical;
    }

    public int getFuseTicks() {
        return fuseTicks;
    }

    /**
     * Transitions the core into its critical meltdown state. Idempotent:
     * repeated explosions hitting an already-critical core will not reset its fuse.
     */
    public void triggerCritical() {
        if (critical || level == null || level.isClientSide) {
            return;
        }
        critical = true;
        fuseTicks = DEFAULT_FUSE_TICKS;

        BlockState state = getBlockState();
        if (state.hasProperty(NuclearCoreBlock.CRITICAL) && !state.getValue(NuclearCoreBlock.CRITICAL)) {
            level.setBlock(worldPosition, state.setValue(NuclearCoreBlock.CRITICAL, true), Block.UPDATE_ALL);
        }
        level.playSound(
                null,
                worldPosition,
                SoundEvents.TNT_PRIMED,
                SoundSource.BLOCKS,
                2.0F,
                0.75F
        );
        syncToClients();
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, NuclearCoreBlockEntity be) {
        if (!(level instanceof ServerLevel serverLevel) || !be.critical) {
            return;
        }

        be.fuseTicks--;
        double px = pos.getX() + 0.5;
        double py = pos.getY() + 0.5;
        double pz = pos.getZ() + 0.5;

        // Visual warning particles
        serverLevel.sendParticles(ParticleTypes.END_ROD, px, py + 0.6, pz, 2, 0.35, 0.35, 0.35, 0.02);
        serverLevel.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, px, py + 0.5, pz, 2, 0.35, 0.35, 0.35, 0.01);
        serverLevel.sendParticles(ParticleTypes.LARGE_SMOKE, px, py + 0.8, pz, 1, 0.25, 0.25, 0.25, 0.02);

        // Escalating alarm ticks (every 10 ticks, accelerating to every 4 ticks in the final second)
        int interval = be.fuseTicks <= 20 ? 4 : 10;
        if (be.fuseTicks > 0 && be.fuseTicks % interval == 0) {
            float progress = 1.0F - (be.fuseTicks / (float) DEFAULT_FUSE_TICKS);
            float pitch = 0.8F + progress * 1.1F;
            serverLevel.playSound(null, pos, SoundEvents.NOTE_BLOCK_PLING.value(), SoundSource.BLOCKS, 1.5F, pitch);
        }

        if (be.fuseTicks <= 0) {
            // Remove before exploding so chained nuclear cores cannot cause infinite recursion
            be.critical = false;
            BlockPos boomBlock = SablePoseHelper.projectBlockPos(serverLevel, pos);
            serverLevel.removeBlock(pos, false);
            serverLevel.explode(
                    null,
                    boomBlock.getX() + 0.5,
                    boomBlock.getY() + 0.5,
                    boomBlock.getZ() + 0.5,
                    EXPLOSION_POWER,
                    true,
                    Level.ExplosionInteraction.TNT
            );
        }
    }

    private void syncToClients() {
        setChanged();
        if (level != null && !level.isClientSide) {
            BlockState state = getBlockState();
            level.sendBlockUpdated(worldPosition, state, state, Block.UPDATE_ALL);
        }
    }

    @Override
    protected void saveAdditional(@NotNull CompoundTag tag, HolderLookup.@NotNull Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putBoolean("Critical", critical);
        tag.putInt("FuseTicks", fuseTicks);
    }

    @Override
    protected void loadAdditional(@NotNull CompoundTag tag, HolderLookup.@NotNull Provider registries) {
        super.loadAdditional(tag, registries);
        critical = tag.getBoolean("Critical");
        fuseTicks = tag.contains("FuseTicks") ? Math.max(0, tag.getInt("FuseTicks")) : DEFAULT_FUSE_TICKS;
    }

    @Override
    public @NotNull CompoundTag getUpdateTag(HolderLookup.@NotNull Provider registries) {
        return saveWithoutMetadata(registries);
    }

    @Override
    public @Nullable Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }
}
