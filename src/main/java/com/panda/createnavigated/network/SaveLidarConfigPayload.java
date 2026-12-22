package com.panda.createnavigated.network;

import com.panda.createnavigated.CreateNavigated;
import com.panda.createnavigated.blockentity.LidarSensorBlockEntity;
import com.panda.createnavigated.menu.LidarSensorMenu;
import com.panda.createnavigated.route.nav.SablePoseHelper;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import org.jetbrains.annotations.NotNull;

public record SaveLidarConfigPayload(
        BlockPos pos,
        int front,
        int back,
        int left,
        int right,
        int height,
        int verticalOffset,
        boolean floorOcclusion,
        int scanIntervalTicks
) implements CustomPacketPayload {

    public static final Type<SaveLidarConfigPayload> TYPE =
            new Type<>(CreateNavigated.asResource("save_lidar_config"));

    public static final StreamCodec<RegistryFriendlyByteBuf, SaveLidarConfigPayload> STREAM_CODEC = StreamCodec.of(
            (buf, p) -> {
                buf.writeBlockPos(p.pos());
                buf.writeVarInt(p.front());
                buf.writeVarInt(p.back());
                buf.writeVarInt(p.left());
                buf.writeVarInt(p.right());
                buf.writeVarInt(p.height());
                buf.writeInt(p.verticalOffset());
                buf.writeBoolean(p.floorOcclusion());
                buf.writeVarInt(p.scanIntervalTicks());
            },
            buf -> new SaveLidarConfigPayload(
                    buf.readBlockPos(),
                    buf.readVarInt(),
                    buf.readVarInt(),
                    buf.readVarInt(),
                    buf.readVarInt(),
                    buf.readVarInt(),
                    buf.readInt(),
                    buf.readBoolean(),
                    buf.readVarInt()
            )
    );

    @Override
    public @NotNull Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(SaveLidarConfigPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (!(context.player() instanceof ServerPlayer player)) return;
            if (!(player.containerMenu instanceof LidarSensorMenu menu)) return;
            if (!menu.blockPos.equals(payload.pos())) return;
            if (SablePoseHelper.distanceSquared(player.level(), player.position(), payload.pos()) > 64.0) return;

            BlockEntity be = player.level().getBlockEntity(payload.pos());
            if (be instanceof LidarSensorBlockEntity lidar) {
                lidar.applyConfig(
                        payload.front(),
                        payload.back(),
                        payload.left(),
                        payload.right(),
                        payload.height(),
                        payload.verticalOffset(),
                        payload.floorOcclusion(),
                        payload.scanIntervalTicks()
                );
            }
        });
    }
}
