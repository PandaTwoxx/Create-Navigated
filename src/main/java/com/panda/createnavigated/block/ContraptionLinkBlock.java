package com.panda.createnavigated.block;

import com.panda.createnavigated.ModBlockEntities;
import com.panda.createnavigated.blockentity.ContraptionLinkBlockEntity;
import com.panda.createnavigated.item.ContraptionLinkItem;
import com.panda.createnavigated.route.network.BoundNetworkData;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * Directional attachable Contraption Link block (Stock Link-style) that binds
 * an adjacent IRouteNetworkHost to a Route Network (Issue #3).
 */
public class ContraptionLinkBlock extends Block implements EntityBlock {
    public static final DirectionProperty FACING = BlockStateProperties.FACING;

    private static final VoxelShape SHAPE_UP = Block.box(3, 0, 3, 13, 8, 13);
    private static final VoxelShape SHAPE_DOWN = Block.box(3, 8, 3, 13, 16, 13);
    private static final VoxelShape SHAPE_NORTH = Block.box(3, 3, 8, 13, 13, 16);
    private static final VoxelShape SHAPE_SOUTH = Block.box(3, 3, 0, 13, 13, 8);
    private static final VoxelShape SHAPE_WEST = Block.box(8, 3, 3, 16, 13, 13);
    private static final VoxelShape SHAPE_EAST = Block.box(0, 3, 3, 8, 13, 13);

    public ContraptionLinkBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.UP));
    }

    public static BlockPos getAttachedPos(BlockPos linkPos, BlockState state) {
        return linkPos.relative(state.getValue(FACING).getOpposite());
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING);
    }

    @Override
    public @Nullable BlockState getStateForPlacement(BlockPlaceContext context) {
        return defaultBlockState().setValue(FACING, context.getClickedFace());
    }

    @Override
    protected @NotNull BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
    }

    @Override
    protected @NotNull BlockState mirror(BlockState state, Mirror mirror) {
        return state.rotate(mirror.getRotation(state.getValue(FACING)));
    }

    @Override
    protected @NotNull VoxelShape getShape(@NotNull BlockState state, @NotNull BlockGetter level, @NotNull BlockPos pos, @NotNull CollisionContext context) {
        return switch (state.getValue(FACING)) {
            case UP -> SHAPE_UP;
            case DOWN -> SHAPE_DOWN;
            case NORTH -> SHAPE_NORTH;
            case SOUTH -> SHAPE_SOUTH;
            case WEST -> SHAPE_WEST;
            case EAST -> SHAPE_EAST;
        };
    }

    @Override
    public @Nullable BlockEntity newBlockEntity(@NotNull BlockPos pos, @NotNull BlockState state) {
        return new ContraptionLinkBlockEntity(ModBlockEntities.CONTRAPTION_LINK.get(), pos, state);
    }


    @Override
    public void setPlacedBy(@NotNull Level level, @NotNull BlockPos pos, @NotNull BlockState state, @Nullable LivingEntity placer, @NotNull ItemStack stack) {
        super.setPlacedBy(level, pos, state, placer, stack);
        if (!level.isClientSide) {
            BlockEntity be = level.getBlockEntity(pos);
            if (be instanceof ContraptionLinkBlockEntity link) {
                BoundNetworkData bound = ContraptionLinkItem.getBoundData(stack);
                if (bound != null) {
                    link.bindToOrJoinNetwork(bound.networkId(), bound.networkName());
                } else {
                    link.createAndBindNetwork("");
                }
            }
        }
    }

    @Override
    protected void neighborChanged(
            @NotNull BlockState state,
            @NotNull Level level,
            @NotNull BlockPos pos,
            @NotNull Block neighborBlock,
            @NotNull BlockPos neighborPos,
            boolean movedByPiston
    ) {
        super.neighborChanged(state, level, pos, neighborBlock, neighborPos, movedByPiston);
        if (!level.isClientSide && neighborPos.equals(getAttachedPos(pos, state))) {
            BlockEntity be = level.getBlockEntity(pos);
            if (be instanceof ContraptionLinkBlockEntity link) {
                link.refreshHostAttachment();
            }
        }
    }

    @Override
    protected @NotNull InteractionResult useWithoutItem(
            @NotNull BlockState state,
            @NotNull Level level,
            @NotNull BlockPos pos,
            @NotNull Player player,
            @NotNull BlockHitResult hitResult
    ) {
        if (!level.isClientSide) {
            BlockEntity be = level.getBlockEntity(pos);
            if (be instanceof ContraptionLinkBlockEntity link) {
                if (link.getNetworkId() != null) {
                    String label = link.getNetworkName().isBlank()
                            ? link.getNetworkId().toString().substring(0, 8)
                            : link.getNetworkName();
                    player.displayClientMessage(Component.literal("Contraption Link: " + label), true);
                } else {
                    player.displayClientMessage(Component.translatable("message.createnavigated.contraption_link.target_unbound"), true);
                }
            }
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }
}
