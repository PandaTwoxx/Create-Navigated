package com.panda.createnavigated.block;

import com.panda.createnavigated.ModBlockEntities;
import com.panda.createnavigated.blockentity.NuclearEngineBlockEntity;
import com.simibubi.create.content.kinetics.base.DirectionalKineticBlock;
import com.simibubi.create.foundation.block.IBE;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Direction.Axis;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.NotNull;

public class NuclearEngineBlock extends DirectionalKineticBlock implements IBE<NuclearEngineBlockEntity> {

    // Matches custom 12x8x16 model bounds [2, 0, 0]..[14, 8, 16] rotated per blockstates/nuclear_engine.json
    private static final VoxelShape SHAPE_NS   = Block.box(2, 0, 0, 14, 15, 16);
    private static final VoxelShape SHAPE_EW   = Block.box(0, 0, 2, 16, 15, 14);
    private static final VoxelShape SHAPE_UP   = Block.box(2, 0, 0, 14, 16, 15);
    private static final VoxelShape SHAPE_DOWN = Block.box(2, 0, 1, 14, 16, 16);


    public NuclearEngineBlock(Properties properties) {
        super(properties);
    }

    @Override
    protected @NotNull VoxelShape getShape(
            @NotNull BlockState state,
            @NotNull BlockGetter level,
            @NotNull BlockPos pos,
            @NotNull CollisionContext context
    ) {
        return switch (state.getValue(FACING)) {
            case NORTH, SOUTH -> SHAPE_NS;
            case EAST, WEST -> SHAPE_EW;
            case UP -> SHAPE_UP;
            case DOWN -> SHAPE_DOWN;
        };
    }

    @Override
    public Axis getRotationAxis(BlockState state) {
        return state.getValue(FACING).getAxis();
    }

    @Override
    public boolean hasShaftTowards(LevelReader world, BlockPos pos, BlockState state, Direction face) {
        return face == state.getValue(FACING).getOpposite();
    }

    @Override
    protected @NotNull ItemInteractionResult useItemOn(
            @NotNull ItemStack stack,
            @NotNull BlockState state,
            @NotNull Level level,
            @NotNull BlockPos pos,
            @NotNull Player player,
            @NotNull InteractionHand hand,
            @NotNull BlockHitResult hitResult
    ) {
        if (level.getBlockEntity(pos) instanceof NuclearEngineBlockEntity engine) {
            if (!level.isClientSide) {
                ItemStack remainder = engine.tryInsertFuel(stack);
                if (remainder.getCount() != stack.getCount()) {
                    if (!player.getAbilities().instabuild) {
                        player.setItemInHand(hand, remainder);
                    }
                    player.displayClientMessage(engine.getStatusMessage(), true);
                } else {
                    player.displayClientMessage(engine.getStatusMessage(), true);
                }
            }
            return ItemInteractionResult.sidedSuccess(level.isClientSide);
        }
        return super.useItemOn(stack, state, level, pos, player, hand, hitResult);
    }

    @Override
    public Class<NuclearEngineBlockEntity> getBlockEntityClass() {
        return NuclearEngineBlockEntity.class;
    }

    @Override
    public BlockEntityType<? extends NuclearEngineBlockEntity> getBlockEntityType() {
        return ModBlockEntities.NUCLEAR_ENGINE.get();
    }
}
