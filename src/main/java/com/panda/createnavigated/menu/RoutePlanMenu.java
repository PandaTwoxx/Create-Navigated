package com.panda.createnavigated.menu;

import com.panda.createnavigated.item.RoutePlanItem;
import com.panda.createnavigated.route.RoutePlanData;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.NotNull;

public class RoutePlanMenu extends AbstractContainerMenu {

    private final InteractionHand hand;
    private final RoutePlanData initialData;

    // Registrate client constructor
    public RoutePlanMenu(MenuType<?> type, int id, Inventory inv, FriendlyByteBuf extraData) {
        this(type, id, inv, extraData.readEnum(InteractionHand.class));
    }

    // Server constructor
    public RoutePlanMenu(MenuType<?> type, int id, Inventory inv, InteractionHand hand) {
        super(type, id);
        this.hand = hand;
        ItemStack stack = inv.player.getItemInHand(hand);
        this.initialData = stack.getItem() instanceof RoutePlanItem
                ? RoutePlanItem.getData(stack)
                : RoutePlanData.DEFAULT;
    }

    public InteractionHand getHand() {
        return hand;
    }

    public RoutePlanData getInitialData() {
        return initialData;
    }

    @Override
    public @NotNull ItemStack quickMoveStack(@NotNull Player player, int index) {
        return ItemStack.EMPTY;
    }

    @Override
    public boolean stillValid(@NotNull Player player) {
        return player.getItemInHand(hand).getItem() instanceof RoutePlanItem;
    }
}
