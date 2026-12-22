package com.panda.createnavigated.blockentity;

import com.panda.createnavigated.ModItems;
import com.panda.createnavigated.ModMenus;
import com.panda.createnavigated.item.RoutePlanItem;
import com.panda.createnavigated.menu.RemoteContraptionControllerMenu;
import com.panda.createnavigated.network.RemoteControllerActionPayload;
import com.panda.createnavigated.route.RoutePlanData;
import com.panda.createnavigated.route.network.IRouteNetworkHost;
import com.panda.createnavigated.route.network.RouteNetworkLookup;
import com.panda.createnavigated.route.network.RouteNetworkNodeType;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.items.ItemStackHandler;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.UUID;

/**
 * Remote Contraption Controller that mounts a Contraption Link to join a Route Network.
 * Lets operators remotely upload/download Route Plans, control Start/Pause/Stop across
 * individual or all connected Onboard Navigation Controllers, and issue manual drive pulses.
 */
public class RemoteContraptionControllerBlockEntity extends BlockEntity implements MenuProvider, IRouteNetworkHost {

    private static final int SYNC_INTERVAL_TICKS = 10;
    private static final int MANUAL_PULSE_TICKS = 15;

    public final ItemStackHandler planInventory = new ItemStackHandler(1) {
        @Override
        public boolean isItemValid(int slot, @NotNull ItemStack stack) {
            return stack.getItem() instanceof RoutePlanItem;
        }

        @Override
        public int getSlotLimit(int slot) {
            return 1;
        }

        @Override
        protected void onContentsChanged(int slot) {
            setChanged();
        }
    };

    private @Nullable UUID routeNetworkId;
    private int syncTicker = 0;

    public RemoteContraptionControllerBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    @Override
    public RouteNetworkNodeType getRouteNetworkNodeType() {
        return RouteNetworkNodeType.REMOTE_CONTROLLER;
    }

    @Override
    public void onRouteNetworkChanged(@Nullable UUID networkId) {
        this.routeNetworkId = networkId;
        setChanged();
        if (level != null && !level.isClientSide) {
            BlockState state = getBlockState();
            level.sendBlockUpdated(worldPosition, state, state, Block.UPDATE_ALL);
            if (level instanceof ServerLevel serverLevel) {
                syncToViewers(serverLevel);
            }
        }
    }

    public @Nullable UUID getRouteNetworkId() {
        return routeNetworkId;
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, RemoteContraptionControllerBlockEntity be) {
        if (!(level instanceof ServerLevel serverLevel)) return;
        be.syncTicker++;
        if (be.syncTicker < SYNC_INTERVAL_TICKS) return;
        be.syncTicker = 0;
        be.syncToViewers(serverLevel);
    }

    public void syncToPlayer(ServerLevel serverLevel, ServerPlayer player) {
        RouteNetworkLookup.sendSyncToPlayer(player, serverLevel, worldPosition, routeNetworkId);
    }

    public void syncToViewers(ServerLevel serverLevel) {
        for (ServerPlayer player : serverLevel.getServer().getPlayerList().getPlayers()) {
            if (player.containerMenu instanceof RemoteContraptionControllerMenu menu && menu.blockPos.equals(worldPosition)) {
                RouteNetworkLookup.sendSyncToPlayer(player, serverLevel, worldPosition, routeNetworkId);
            }
        }
    }

    public void handleRemoteAction(
            ServerLevel serverLevel,
            ServerPlayer player,
            BlockPos targetPos,
            ResourceKey<Level> targetDim,
            int action,
            int driveChannel,
            int driveStrength
    ) {
        if (routeNetworkId == null && action != RemoteControllerActionPayload.ACTION_REFRESH) {
            player.displayClientMessage(Component.translatable("message.createnavigated.remote_controller.no_network"), true);
            return;
        }

        switch (action) {
            case RemoteControllerActionPayload.ACTION_REFRESH -> {}
            case RemoteControllerActionPayload.ACTION_START -> {
                OnboardNavControllerBlockEntity target = RouteNetworkLookup.findLoadedController(serverLevel, routeNetworkId, targetPos, targetDim);
                if (target != null) {
                    target.startRoute();
                } else {
                    player.displayClientMessage(Component.translatable("message.createnavigated.remote_controller.unavailable"), true);
                }
            }
            case RemoteControllerActionPayload.ACTION_PAUSE -> {
                OnboardNavControllerBlockEntity target = RouteNetworkLookup.findLoadedController(serverLevel, routeNetworkId, targetPos, targetDim);
                if (target != null) {
                    target.pauseRoute();
                }
            }
            case RemoteControllerActionPayload.ACTION_STOP -> {
                OnboardNavControllerBlockEntity target = RouteNetworkLookup.findLoadedController(serverLevel, routeNetworkId, targetPos, targetDim);
                if (target != null) {
                    target.stopRoute();
                }
            }
            case RemoteControllerActionPayload.ACTION_START_ALL -> {
                List<OnboardNavControllerBlockEntity> all = RouteNetworkLookup.findAllLoadedControllers(serverLevel, routeNetworkId);
                for (OnboardNavControllerBlockEntity ctrl : all) {
                    ctrl.startRoute();
                }
                player.displayClientMessage(Component.translatable("message.createnavigated.remote_controller.started_all", all.size()), true);
            }
            case RemoteControllerActionPayload.ACTION_STOP_ALL -> {
                List<OnboardNavControllerBlockEntity> all = RouteNetworkLookup.findAllLoadedControllers(serverLevel, routeNetworkId);
                for (OnboardNavControllerBlockEntity ctrl : all) {
                    ctrl.stopRoute();
                }
                player.displayClientMessage(Component.translatable("message.createnavigated.remote_controller.stopped_all", all.size()), true);
            }
            case RemoteControllerActionPayload.ACTION_PUSH_PLAN -> {
                ItemStack planStack = planInventory.getStackInSlot(0);
                if (!(planStack.getItem() instanceof RoutePlanItem)) {
                    player.displayClientMessage(Component.translatable("message.createnavigated.remote_controller.no_plan"), true);
                    break;
                }
                OnboardNavControllerBlockEntity target = RouteNetworkLookup.findLoadedController(serverLevel, routeNetworkId, targetPos, targetDim);
                if (target == null) {
                    player.displayClientMessage(Component.translatable("message.createnavigated.remote_controller.unavailable"), true);
                    break;
                }
                RoutePlanData data = RoutePlanItem.getData(planStack);
                target.applyRemoteRoutePlan(data);
                player.displayClientMessage(Component.translatable("message.createnavigated.remote_controller.plan_pushed"), true);
            }
            case RemoteControllerActionPayload.ACTION_PUSH_ALL -> {
                ItemStack planStack = planInventory.getStackInSlot(0);
                if (!(planStack.getItem() instanceof RoutePlanItem)) {
                    player.displayClientMessage(Component.translatable("message.createnavigated.remote_controller.no_plan"), true);
                    break;
                }
                RoutePlanData data = RoutePlanItem.getData(planStack);
                List<OnboardNavControllerBlockEntity> all = RouteNetworkLookup.findAllLoadedControllers(serverLevel, routeNetworkId);
                for (OnboardNavControllerBlockEntity ctrl : all) {
                    ctrl.applyRemoteRoutePlan(data);
                }
                player.displayClientMessage(Component.translatable("message.createnavigated.remote_controller.plan_pushed_all", all.size()), true);
            }
            case RemoteControllerActionPayload.ACTION_PULL_PLAN -> {
                OnboardNavControllerBlockEntity target = RouteNetworkLookup.findLoadedController(serverLevel, routeNetworkId, targetPos, targetDim);
                if (target == null) {
                    player.displayClientMessage(Component.translatable("message.createnavigated.remote_controller.unavailable"), true);
                    break;
                }
                RoutePlanData data = target.getRoutePlanData();
                if (data == null) {
                    player.displayClientMessage(Component.translatable("message.createnavigated.remote_controller.target_no_plan"), true);
                    break;
                }
                ItemStack slotStack = planInventory.getStackInSlot(0);
                if (slotStack.getItem() instanceof RoutePlanItem) {
                    RoutePlanItem.setData(slotStack, data);
                    setChanged();
                } else if (slotStack.isEmpty()) {
                    ItemStack copy = new ItemStack(ModItems.ROUTE_PLAN.get());
                    RoutePlanItem.setData(copy, data);
                    planInventory.setStackInSlot(0, copy);
                }
                player.displayClientMessage(Component.translatable("message.createnavigated.remote_controller.plan_pulled"), true);
            }
            case RemoteControllerActionPayload.ACTION_DRIVE -> {
                OnboardNavControllerBlockEntity target = RouteNetworkLookup.findLoadedController(serverLevel, routeNetworkId, targetPos, targetDim);
                if (target != null) {
                    if (driveChannel < 0 || driveStrength <= 0) {
                        target.applyManualOverride(0, 0, 0);
                    } else {
                        target.applyManualOverride(driveChannel, driveStrength, MANUAL_PULSE_TICKS);
                    }
                }
            }
            default -> {}
        }

        syncToViewers(serverLevel);
    }

    @Override
    protected void saveAdditional(@NotNull CompoundTag tag, HolderLookup.@NotNull Provider registries) {
        super.saveAdditional(tag, registries);
        tag.put("PlanInventory", planInventory.serializeNBT(registries));
        if (routeNetworkId != null) {
            tag.putUUID("RouteNetworkId", routeNetworkId);
        }
    }

    @Override
    protected void loadAdditional(@NotNull CompoundTag tag, HolderLookup.@NotNull Provider registries) {
        super.loadAdditional(tag, registries);
        if (tag.contains("PlanInventory", Tag.TAG_COMPOUND)) {
            planInventory.deserializeNBT(registries, tag.getCompound("PlanInventory"));
        }
        routeNetworkId = tag.hasUUID("RouteNetworkId") ? tag.getUUID("RouteNetworkId") : null;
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
        return Component.translatable("block.createnavigated.remote_controller");
    }

    @Override
    public @Nullable AbstractContainerMenu createMenu(int id, @NotNull Inventory inv, @NotNull Player player) {
        return new RemoteContraptionControllerMenu(ModMenus.REMOTE_CONTROLLER.get(), id, inv, this);
    }
}
