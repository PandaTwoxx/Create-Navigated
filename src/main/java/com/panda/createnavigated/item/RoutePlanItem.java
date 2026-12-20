package com.panda.createnavigated.item;

import com.panda.createnavigated.ModDataComponents;
import com.panda.createnavigated.ModMenus;
import com.panda.createnavigated.menu.RoutePlanMenu;
import com.panda.createnavigated.route.RouteConfig;
import com.panda.createnavigated.route.RouteMode;
import com.panda.createnavigated.route.RoutePlanData;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * Route Plan item storing pure route configuration and ordered instructions
 * in a NeoForge 1.21.1 Data Component (no pathfinding logic).
 */
public class RoutePlanItem extends Item {

    public RoutePlanItem(Properties properties) {
        super(properties);
    }

    public static RoutePlanData getData(ItemStack stack) {
        return stack.getOrDefault(ModDataComponents.ROUTE_PLAN_DATA.get(), RoutePlanData.DEFAULT);
    }

    public static void setData(ItemStack stack, RoutePlanData data) {
        stack.set(ModDataComponents.ROUTE_PLAN_DATA.get(), data);
    }

    @Override
    public @NotNull InteractionResultHolder<ItemStack> use(@NotNull Level level, @NotNull Player player, @NotNull InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (!level.isClientSide && player instanceof ServerPlayer serverPlayer) {
            serverPlayer.openMenu(new MenuProvider() {
                @Override
                public @NotNull Component getDisplayName() {
                    return stack.getHoverName();
                }

                @Override
                public @Nullable AbstractContainerMenu createMenu(int containerId, @NotNull Inventory playerInventory, @NotNull Player p) {
                    return new RoutePlanMenu(ModMenus.ROUTE_PLAN.get(), containerId, playerInventory, hand);
                }
            }, buf -> buf.writeEnum(hand));
        }
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
    }

    @Override
    public void appendHoverText(@NotNull ItemStack stack, @NotNull TooltipContext context, @NotNull List<Component> tooltip, @NotNull TooltipFlag flag) {
        RoutePlanData data = getData(stack);
        RouteConfig config = data.config();

        tooltip.add(config.mode().displayName().copy().withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.translatable("tooltip.createnavigated.route_plan.steps", data.instructions().size())
                .withStyle(ChatFormatting.DARK_AQUA));

        if (config.hasDock()) {
            BlockPos dock = config.dockPos();
            tooltip.add(Component.translatable("tooltip.createnavigated.route_plan.dock", dock.getX(), dock.getY(), dock.getZ())
                    .withStyle(ChatFormatting.GOLD));
        }

        if (config.mode() == RouteMode.MODE_3D && config.ballisticTrajectory()) {
            tooltip.add(Component.translatable("tooltip.createnavigated.route_plan.ballistic")
                    .withStyle(ChatFormatting.LIGHT_PURPLE));
        }

        super.appendHoverText(stack, context, tooltip, flag);
    }
}
