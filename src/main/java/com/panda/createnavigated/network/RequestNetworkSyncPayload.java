package com.panda.createnavigated.network;

import com.panda.createnavigated.CreateNavigated;
import com.panda.createnavigated.blockentity.RouteDisplayBlockEntity;
import com.panda.createnavigated.menu.RouteDisplayMenu;
import com.panda.createnavigated.route.nav.SablePoseHelper;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import org.jetbrains.annotations.NotNull;

/**
 * Serverbound refresh request for Route Display screens.
 */
public record RequestNetworkSyncPayload(BlockPos hostPos) implements CustomPacketPayload {

    public static final Type<RequestNetworkSyncPayload> TYPE =
            new Type<>(CreateNavigated.asResource("request_network_sync"));

    public static final StreamCodec<RegistryFriendlyByteBuf, RequestNetworkSyncPayload> STREAM_CODEC = StreamCodec.of(
            (buf, p) -> buf.writeBlockPos(p.hostPos()),
            buf -> new RequestNetworkSyncPayload(buf.readBlockPos())
    );

    @Override
    public @NotNull Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(RequestNetworkSyncPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (!(context.player() instanceof ServerPlayer player)) return;
            if (!(player.containerMenu instanceof RouteDisplayMenu menu)) return;
            if (!menu.blockPos.equals(payload.hostPos())) return;
            if (SablePoseHelper.distanceSquared(player.level(), player.position(), payload.hostPos()) > 64.0) return;

            BlockEntity be = player.level().getBlockEntity(payload.hostPos());
            if (be instanceof RouteDisplayBlockEntity display && player.level() instanceof ServerLevel serverLevel) {
                display.syncToPlayer(serverLevel, player);
            }
        });
    }
}
