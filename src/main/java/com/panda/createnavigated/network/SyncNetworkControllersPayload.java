package com.panda.createnavigated.network;

import com.panda.createnavigated.CreateNavigated;
import com.panda.createnavigated.menu.RemoteContraptionControllerMenu;
import com.panda.createnavigated.menu.RouteDisplayMenu;
import com.panda.createnavigated.route.network.NetworkControllerSnapshot;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.UUID;

/**
 * Clientbound snapshot of all Onboard Navigation Controllers on a Route Network,
 * delivered to open Route Display and Remote Contraption Controller menus.
 */
public record SyncNetworkControllersPayload(
        BlockPos hostPos,
        @Nullable UUID networkId,
        String networkName,
        List<NetworkControllerSnapshot> controllers
) implements CustomPacketPayload {

    public static final Type<SyncNetworkControllersPayload> TYPE =
            new Type<>(CreateNavigated.asResource("sync_network_controllers"));

    public static final StreamCodec<RegistryFriendlyByteBuf, SyncNetworkControllersPayload> STREAM_CODEC = StreamCodec.of(
            (buf, p) -> {
                buf.writeBlockPos(p.hostPos());
                buf.writeBoolean(p.networkId() != null);
                if (p.networkId() != null) {
                    buf.writeUUID(p.networkId());
                }
                buf.writeUtf(p.networkName() == null ? "" : p.networkName(), 64);
                NetworkControllerSnapshot.LIST_STREAM_CODEC.encode(buf, p.controllers());
            },
            buf -> {
                BlockPos hostPos = buf.readBlockPos();
                UUID netId = buf.readBoolean() ? buf.readUUID() : null;
                String netName = buf.readUtf(64);
                List<NetworkControllerSnapshot> list = NetworkControllerSnapshot.LIST_STREAM_CODEC.decode(buf);
                return new SyncNetworkControllersPayload(hostPos, netId, netName, list);
            }
    );

    @Override
    public @NotNull Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(SyncNetworkControllersPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            Player player = context.player();
            if (player.containerMenu instanceof RouteDisplayMenu displayMenu && displayMenu.blockPos.equals(payload.hostPos())) {
                displayMenu.updateNetworkSnapshot(payload.networkId(), payload.networkName(), payload.controllers());
            } else if (player.containerMenu instanceof RemoteContraptionControllerMenu remoteMenu && remoteMenu.blockPos.equals(payload.hostPos())) {
                remoteMenu.updateNetworkSnapshot(payload.networkId(), payload.networkName(), payload.controllers());
            }
        });
    }
}
