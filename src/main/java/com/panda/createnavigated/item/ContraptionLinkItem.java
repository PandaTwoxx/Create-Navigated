package com.panda.createnavigated.item;

import com.panda.createnavigated.ModDataComponents;
import com.panda.createnavigated.block.ContraptionLinkBlock;
import com.panda.createnavigated.blockentity.ContraptionLinkBlockEntity;
import com.panda.createnavigated.route.network.BoundNetworkData;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.UUID;

/**
 * Contraption Link item with Create Stock Link / Display Link UX:
 * - Placing a fresh item automatically creates a new Route Network.
 * - Right-clicking an existing Contraption Link copies its network ID & name onto this item.
 * - Placing a bound item attaches to the host and immediately joins that Route Network.
 * - Shift + Right-click in the air clears the binding so you can start a new network.
 */
public class ContraptionLinkItem extends BlockItem {

    public ContraptionLinkItem(Block block, Properties properties) {
        super(block, properties);
    }

    public static @Nullable BoundNetworkData getBoundData(ItemStack stack) {
        return stack.get(ModDataComponents.BOUND_ROUTE_NETWORK.get());
    }

    public static void setBoundData(ItemStack stack, @Nullable BoundNetworkData data) {
        if (data == null) {
            stack.remove(ModDataComponents.BOUND_ROUTE_NETWORK.get());
        } else {
            stack.set(ModDataComponents.BOUND_ROUTE_NETWORK.get(), data);
        }
    }

    @Override
    public @NotNull InteractionResult useOn(@NotNull UseOnContext context) {
        Level level = context.getLevel();
        BlockPos pos = context.getClickedPos();
        Player player = context.getPlayer();
        ItemStack stack = context.getItemInHand();

        if (level.getBlockState(pos).getBlock() instanceof ContraptionLinkBlock) {
            if (!level.isClientSide && player != null) {
                BlockEntity be = level.getBlockEntity(pos);
                if (be instanceof ContraptionLinkBlockEntity link && link.getNetworkId() != null) {
                    UUID netId = link.getNetworkId();
                    String netName = link.getNetworkName();
                    BoundNetworkData bound = new BoundNetworkData(netId, netName);
                    setBoundData(stack, bound);
                    player.displayClientMessage(
                            Component.translatable("message.createnavigated.contraption_link.bound", bound.displayName())
                                    .withStyle(ChatFormatting.GOLD),
                            true
                    );
                } else {
                    player.displayClientMessage(
                            Component.translatable("message.createnavigated.contraption_link.target_unbound")
                                    .withStyle(ChatFormatting.GRAY),
                            true
                    );
                }
            }
            return InteractionResult.sidedSuccess(level.isClientSide);
        }

        return super.useOn(context);
    }

    @Override
    public @NotNull InteractionResultHolder<ItemStack> use(@NotNull Level level, @NotNull Player player, @NotNull InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (player.isShiftKeyDown() && getBoundData(stack) != null) {
            if (!level.isClientSide) {
                setBoundData(stack, null);
                player.displayClientMessage(
                        Component.translatable("message.createnavigated.contraption_link.cleared")
                                .withStyle(ChatFormatting.YELLOW),
                        true
                );
            }
            return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
        }
        return super.use(level, player, hand);
    }

    @Override
    public void appendHoverText(@NotNull ItemStack stack, @NotNull TooltipContext context, @NotNull List<Component> tooltip, @NotNull TooltipFlag flag) {
        BoundNetworkData bound = getBoundData(stack);
        if (bound != null) {
            tooltip.add(Component.translatable("tooltip.createnavigated.contraption_link.bound", bound.displayName())
                    .withStyle(ChatFormatting.GOLD));
            tooltip.add(Component.translatable("tooltip.createnavigated.contraption_link.clear_hint")
                    .withStyle(ChatFormatting.DARK_GRAY));
        } else {
            tooltip.add(Component.translatable("tooltip.createnavigated.contraption_link.unbound")
                    .withStyle(ChatFormatting.GRAY));
        }
        super.appendHoverText(stack, context, tooltip, flag);
    }
}
