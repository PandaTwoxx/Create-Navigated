package com.panda.createnavigated.blockentity;

import com.panda.createnavigated.ModMenus;
import com.panda.createnavigated.menu.RouteDisplayMenu;
import com.panda.createnavigated.route.network.IRouteNetworkHost;
import com.panda.createnavigated.route.network.RouteNetworkLookup;
import com.panda.createnavigated.route.network.RouteNetworkNodeType;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.UUID;

/**
 * Route Display block entity that mounts a Contraption Link to join a Route Network
 * and streams live telemetry of all connected Onboard Navigation Controllers to viewers.
 */
public class RouteDisplayBlockEntity extends BlockEntity implements MenuProvider, IRouteNetworkHost {

    private static final int SYNC_INTERVAL_TICKS = 10;

    private @Nullable UUID routeNetworkId;
    private int syncTicker = 0;

    public RouteDisplayBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    @Override
    public RouteNetworkNodeType getRouteNetworkNodeType() {
        return RouteNetworkNodeType.ROUTE_DISPLAY;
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

    public static void serverTick(Level level, BlockPos pos, BlockState state, RouteDisplayBlockEntity be) {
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
            if (player.containerMenu instanceof RouteDisplayMenu menu && menu.blockPos.equals(worldPosition)) {
                RouteNetworkLookup.sendSyncToPlayer(player, serverLevel, worldPosition, routeNetworkId);
            }
        }
    }

    @Override
    protected void saveAdditional(@NotNull CompoundTag tag, HolderLookup.@NotNull Provider registries) {
        super.saveAdditional(tag, registries);
        if (routeNetworkId != null) {
            tag.putUUID("RouteNetworkId", routeNetworkId);
        }
    }

    @Override
    protected void loadAdditional(@NotNull CompoundTag tag, HolderLookup.@NotNull Provider registries) {
        super.loadAdditional(tag, registries);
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
        return Component.translatable("block.createnavigated.route_display");
    }

    @Override
    public @Nullable AbstractContainerMenu createMenu(int id, @NotNull Inventory inv, @NotNull Player player) {
        return new RouteDisplayMenu(ModMenus.ROUTE_DISPLAY.get(), id, inv, this);
    }
}
