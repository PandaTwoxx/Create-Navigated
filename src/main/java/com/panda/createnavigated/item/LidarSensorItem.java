package com.panda.createnavigated.item;

import com.panda.createnavigated.ModDataComponents;
import com.panda.createnavigated.block.OnboardNavControllerBlock;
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
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * Lidar Sensor item: right-click an Onboard Navigation Controller to bind it,
 * then place the lidar to feed distance-scanned blocks into that controller's Storage Disk.
 */
public class LidarSensorItem extends BlockItem {

    public LidarSensorItem(Block block, Properties properties) {
        super(block, properties);
    }

    public static @Nullable BlockPos getLinkedController(ItemStack stack) {
        return stack.get(ModDataComponents.LINKED_CONTROLLER_POS.get());
    }

    public static void setLinkedController(ItemStack stack, @Nullable BlockPos pos) {
        if (pos == null) {
            stack.remove(ModDataComponents.LINKED_CONTROLLER_POS.get());
        } else {
            stack.set(ModDataComponents.LINKED_CONTROLLER_POS.get(), pos.immutable());
        }
    }

    @Override
    public @NotNull InteractionResult useOn(@NotNull UseOnContext context) {
        Level level = context.getLevel();
        BlockPos pos = context.getClickedPos();
        Player player = context.getPlayer();
        ItemStack stack = context.getItemInHand();

        if (level.getBlockState(pos).getBlock() instanceof OnboardNavControllerBlock) {
            if (!level.isClientSide && player != null) {
                setLinkedController(stack, pos);
                player.displayClientMessage(
                        Component.translatable("message.createnavigated.lidar_sensor.linked",
                                pos.getX(), pos.getY(), pos.getZ()).withStyle(ChatFormatting.GOLD),
                        true
                );
            }
            return InteractionResult.sidedSuccess(level.isClientSide);
        }
        return super.useOn(context);
    }

    @Override
    public @NotNull InteractionResultHolder<ItemStack> use(@NotNull Level level, @NotNull Player player, @NotNull InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (player.isShiftKeyDown() && getLinkedController(stack) != null) {
            if (!level.isClientSide) {
                setLinkedController(stack, null);
                player.displayClientMessage(
                        Component.translatable("message.createnavigated.lidar_sensor.cleared")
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
        BlockPos linked = getLinkedController(stack);
        if (linked != null) {
            tooltip.add(Component.translatable("tooltip.createnavigated.lidar_sensor.linked",
                    linked.getX(), linked.getY(), linked.getZ()).withStyle(ChatFormatting.GOLD));
        } else {
            tooltip.add(Component.translatable("tooltip.createnavigated.lidar_sensor.unlinked")
                    .withStyle(ChatFormatting.GRAY));
        }
        super.appendHoverText(stack, context, tooltip, flag);
    }
}
