package com.panda.createnavigated.block;

import com.panda.createnavigated.ModBlockEntities;
import com.panda.createnavigated.blockentity.NuclearCoreBlockEntity;
import com.simibubi.create.content.equipment.wrench.IWrenchable;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Explosion;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

public class NuclearCoreBlock extends Block implements EntityBlock, IWrenchable {
    public static final BooleanProperty CRITICAL = BooleanProperty.create("critical");
    private static final VoxelShape SHAPE = Block.box(2, 0, 2, 14, 14, 14);

    public NuclearCoreBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(CRITICAL, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(CRITICAL);
    }

    @Override
    protected @NotNull VoxelShape getShape(@NotNull BlockState state, @NotNull BlockGetter level, @NotNull BlockPos pos, @NotNull CollisionContext context) {
        return SHAPE;
    }

    @Override
    protected @NotNull VoxelShape getCollisionShape(@NotNull BlockState state, @NotNull BlockGetter level, @NotNull BlockPos pos, @NotNull CollisionContext context) {
        return SHAPE;
    }

    @Override
    public boolean dropFromExplosion(@NotNull Explosion explosion) {
        return false;
    }

    @Override
    public void onBlockExploded(@NotNull BlockState state, @NotNull Level level, @NotNull BlockPos pos, @NotNull Explosion explosion) {
        if (!level.isClientSide && level.getBlockEntity(pos) instanceof NuclearCoreBlockEntity core) {
            core.triggerCritical();
        }
        // Intentionally do NOT remove the block so it enters its critical meltdown countdown instead of popping.
    }

    @Override
    public @Nullable BlockEntity newBlockEntity(@NotNull BlockPos pos, @NotNull BlockState state) {
        return ModBlockEntities.NUCLEAR_CORE.create(pos, state);
    }

    @Override
    public @Nullable <T extends BlockEntity> BlockEntityTicker<T> getTicker(
            @NotNull Level level,
            @NotNull BlockState state,
            @NotNull BlockEntityType<T> type
    ) {
        if (level.isClientSide || type != ModBlockEntities.NUCLEAR_CORE.get()) {
            return null;
        }
        return (lvl, pos, st, be) -> NuclearCoreBlockEntity.serverTick(lvl, pos, st, (NuclearCoreBlockEntity) be);
    }
}
