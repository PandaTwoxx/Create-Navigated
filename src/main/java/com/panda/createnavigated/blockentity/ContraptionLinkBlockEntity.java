package com.panda.createnavigated.blockentity;

import com.panda.createnavigated.ModMenus;
import com.panda.createnavigated.block.ContraptionLinkBlock;
import com.panda.createnavigated.menu.ContraptionLinkMenu;
import com.panda.createnavigated.route.network.IRouteNetworkHost;
import com.panda.createnavigated.route.network.NetworkNode;
import com.panda.createnavigated.route.network.RouteNetworkNodeType;
import com.panda.createnavigated.route.network.RouteNetworkSavedData;
import com.panda.createnavigated.route.network.RouteNetworkSavedData.NetworkRecord;
import com.panda.createnavigated.route.network.RouteNetworkSavedData.NetworkSummary;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.UUID;

/**
 * Persists a Contraption Link's Route Network binding and registers/unregisters both
 * itself and any adjacent IRouteNetworkHost with RouteNetworkSavedData.
 */
public class ContraptionLinkBlockEntity extends BlockEntity implements MenuProvider {

    private @Nullable UUID networkId;
    private String networkName = "";
    private @Nullable BlockPos attachedHostPos;
    private @Nullable RouteNetworkNodeType attachedHostType;
    private boolean registered = false;

    public ContraptionLinkBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    public @Nullable UUID getNetworkId() {
        return networkId;
    }

    public String getNetworkName() {
        return networkName;
    }

    public @Nullable BlockPos getAttachedHostPos() {
        return attachedHostPos;
    }

    public @Nullable RouteNetworkNodeType getAttachedHostType() {
        return attachedHostType;
    }

    @Override
    public void onLoad() {
        super.onLoad();
        if (level instanceof ServerLevel serverLevel) {
            detectHost();
            registerInNetwork(serverLevel);
        }
    }

    @Override
    public void setRemoved() {
        if (level instanceof ServerLevel serverLevel) {
            unregisterFromNetwork(serverLevel);
        }
        super.setRemoved();
    }

    @Override
    public void onChunkUnloaded() {
        if (level instanceof ServerLevel serverLevel) {
            unregisterFromNetwork(serverLevel);
        }
        super.onChunkUnloaded();
    }

    public void refreshHostAttachment() {
        if (!(level instanceof ServerLevel serverLevel)) return;
        BlockPos prevPos = attachedHostPos;
        RouteNetworkNodeType prevType = attachedHostType;

        detectHost();
        if (prevPos != null && (!prevPos.equals(attachedHostPos) || prevType != attachedHostType)) {
            RouteNetworkSavedData data = RouteNetworkSavedData.get(serverLevel);
            if (networkId != null && prevType != null) {
                data.leaveNetwork(networkId, new NetworkNode(prevPos, serverLevel.dimension(), prevType));
            }
            BlockEntity oldBe = serverLevel.getBlockEntity(prevPos);
            if (oldBe instanceof IRouteNetworkHost oldHost) {
                oldHost.onRouteNetworkChanged(null);
            }
        }
        if (networkId != null && attachedHostPos != null && attachedHostType != null) {
            RouteNetworkSavedData data = RouteNetworkSavedData.get(serverLevel);
            data.joinNetwork(networkId, networkName, new NetworkNode(attachedHostPos, serverLevel.dimension(), attachedHostType));
            BlockEntity newBe = serverLevel.getBlockEntity(attachedHostPos);
            if (newBe instanceof IRouteNetworkHost newHost) {
                newHost.onRouteNetworkChanged(networkId);
            }
        }
        syncToClient();
    }

    private void detectHost() {
        if (level == null) return;
        BlockPos target = ContraptionLinkBlock.getAttachedPos(worldPosition, getBlockState());
        BlockEntity be = level.getBlockEntity(target);
        if (be instanceof IRouteNetworkHost host) {
            this.attachedHostPos = target.immutable();
            this.attachedHostType = host.getRouteNetworkNodeType();
        } else {
            this.attachedHostPos = null;
            this.attachedHostType = null;
        }
    }

    private void registerInNetwork(ServerLevel serverLevel) {
        if (networkId == null) return;
        RouteNetworkSavedData data = RouteNetworkSavedData.get(serverLevel);
        NetworkRecord rec = data.joinNetwork(networkId, networkName,
                new NetworkNode(worldPosition, serverLevel.dimension(), RouteNetworkNodeType.CONTRAPTION_LINK));
        this.networkName = rec.getName();

        if (attachedHostPos != null && attachedHostType != null) {
            data.joinNetwork(networkId, networkName,
                    new NetworkNode(attachedHostPos, serverLevel.dimension(), attachedHostType));
            BlockEntity be = serverLevel.getBlockEntity(attachedHostPos);
            if (be instanceof IRouteNetworkHost host) {
                host.onRouteNetworkChanged(networkId);
            }
        }
        registered = true;
    }

    private void unregisterFromNetwork(ServerLevel serverLevel) {
        if (!registered || networkId == null) {
            registered = false;
            return;
        }
        RouteNetworkSavedData data = RouteNetworkSavedData.get(serverLevel);
        data.leaveNetwork(networkId, new NetworkNode(worldPosition, serverLevel.dimension(), RouteNetworkNodeType.CONTRAPTION_LINK));
        if (attachedHostPos != null && attachedHostType != null) {
            data.leaveNetwork(networkId, new NetworkNode(attachedHostPos, serverLevel.dimension(), attachedHostType));
            BlockEntity be = serverLevel.getBlockEntity(attachedHostPos);
            if (be instanceof IRouteNetworkHost host) {
                host.onRouteNetworkChanged(null);
            }
        }
        registered = false;
    }

    public void createAndBindNetwork(String name) {
        if (!(level instanceof ServerLevel serverLevel)) return;
        unregisterFromNetwork(serverLevel);
        RouteNetworkSavedData data = RouteNetworkSavedData.get(serverLevel);
        NetworkRecord rec = data.createNetwork(name);
        this.networkId = rec.getId();
        this.networkName = rec.getName();
        detectHost();
        registerInNetwork(serverLevel);
        syncToClient();
    }

    public void bindToOrJoinNetwork(UUID targetId, String fallbackName) {
        if (!(level instanceof ServerLevel serverLevel)) return;
        unregisterFromNetwork(serverLevel);
        RouteNetworkSavedData data = RouteNetworkSavedData.get(serverLevel);
        NetworkRecord existing = data.getNetwork(targetId);
        this.networkId = targetId;
        this.networkName = existing != null ? existing.getName() : (fallbackName == null ? "" : fallbackName);
        detectHost();
        registerInNetwork(serverLevel);
        syncToClient();
    }

    public void joinNetwork(UUID targetId) {
        if (!(level instanceof ServerLevel serverLevel)) return;
        RouteNetworkSavedData data = RouteNetworkSavedData.get(serverLevel);
        NetworkRecord existing = data.getNetwork(targetId);
        if (existing == null) return;

        unregisterFromNetwork(serverLevel);
        this.networkId = existing.getId();
        this.networkName = existing.getName();
        detectHost();
        registerInNetwork(serverLevel);
        syncToClient();
    }

    public void renameCurrentNetwork(String newName) {
        if (!(level instanceof ServerLevel serverLevel) || networkId == null) return;
        RouteNetworkSavedData data = RouteNetworkSavedData.get(serverLevel);
        if (data.renameNetwork(networkId, newName)) {
            NetworkRecord rec = data.getNetwork(networkId);
            if (rec != null) {
                this.networkName = rec.getName();
            }
            syncToClient();
        }
    }

    public void unlinkNetwork() {
        if (!(level instanceof ServerLevel serverLevel)) return;
        unregisterFromNetwork(serverLevel);
        this.networkId = null;
        this.networkName = "";
        syncToClient();
    }

    public void writeMenuOpenData(RegistryFriendlyByteBuf buf) {
        buf.writeBlockPos(worldPosition);
        if (level instanceof ServerLevel serverLevel) {
            detectHost();
            RouteNetworkSavedData data = RouteNetworkSavedData.get(serverLevel);
            List<NetworkSummary> summaries = data.listSummaries();
            buf.writeVarInt(summaries.size());
            for (NetworkSummary summary : summaries) {
                buf.writeUUID(summary.id());
                buf.writeUtf(summary.name(), 64);
                buf.writeVarInt(summary.nodeCount());
            }
            buf.writeBoolean(attachedHostType != null);
            if (attachedHostType != null) {
                buf.writeUtf(attachedHostType.key(), 32);
            }
        } else {
            buf.writeVarInt(0);
            buf.writeBoolean(false);
        }
    }

    private void syncToClient() {
        setChanged();
        if (level != null && !level.isClientSide) {
            BlockState state = getBlockState();
            level.sendBlockUpdated(worldPosition, state, state, Block.UPDATE_ALL);
        }
    }

    @Override
    protected void saveAdditional(@NotNull CompoundTag tag, HolderLookup.@NotNull Provider registries) {
        super.saveAdditional(tag, registries);
        if (networkId != null) {
            tag.putUUID("NetworkId", networkId);
            tag.putString("NetworkName", networkName);
        }
        if (attachedHostType != null) {
            tag.putString("AttachedHostType", attachedHostType.key());
        }
    }

    @Override
    protected void loadAdditional(@NotNull CompoundTag tag, HolderLookup.@NotNull Provider registries) {
        super.loadAdditional(tag, registries);
        if (tag.hasUUID("NetworkId")) {
            networkId = tag.getUUID("NetworkId");
            networkName = tag.getString("NetworkName");
        } else {
            networkId = null;
            networkName = "";
        }
        attachedHostType = tag.contains("AttachedHostType")
                ? RouteNetworkNodeType.fromKey(tag.getString("AttachedHostType"))
                : null;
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
        return Component.translatable("block.createnavigated.contraption_link");
    }

    @Override
    public @Nullable AbstractContainerMenu createMenu(int id, @NotNull Inventory inv, @NotNull Player player) {
        return new ContraptionLinkMenu(ModMenus.CONTRAPTION_LINK.get(), id, inv, this);
    }
}
