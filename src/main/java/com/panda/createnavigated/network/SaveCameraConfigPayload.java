package com.panda.createnavigated.network;

import com.panda.createnavigated.CreateNavigated;
import com.panda.createnavigated.blockentity.CameraSensorBlockEntity;
import com.panda.createnavigated.route.nav.SablePoseHelper;
import com.panda.createnavigated.menu.CameraSensorMenu;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import org.jetbrains.annotations.NotNull;

public record SaveCameraConfigPayload(
        BlockPos pos,
        int width,
        int height,
        int depth,
        int lateralOffset,
        int verticalOffset,
        boolean floorOcclusion,
        int scanIntervalTicks
) implements CustomPacketPayload {

    public static final Type<SaveCameraConfigPayload> TYPE =
            new Type<>(CreateNavigated.asResource("save_camera_config"));

    public static final StreamCodec<RegistryFriendlyByteBuf, SaveCameraConfigPayload> STREAM_CODEC = StreamCodec.of(
            (buf, p) -> {
                buf.writeBlockPos(p.pos());
                buf.writeVarInt(p.width());
                buf.writeVarInt(p.height());
                buf.writeVarInt(p.depth());
                buf.writeInt(p.lateralOffset());
                buf.writeInt(p.verticalOffset());
                buf.writeBoolean(p.floorOcclusion());
                buf.writeVarInt(p.scanIntervalTicks());
            },
            buf -> new SaveCameraConfigPayload(
                    buf.readBlockPos(),
                    buf.readVarInt(),
                    buf.readVarInt(),
                    buf.readVarInt(),
                    buf.readInt(),
                    buf.readInt(),
                    buf.readBoolean(),
                    buf.readVarInt()
            )
    );

    @Override
    public @NotNull Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(SaveCameraConfigPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (!(context.player() instanceof ServerPlayer player)) return;
            if (!(player.containerMenu instanceof CameraSensorMenu menu)) return;
            if (!menu.blockPos.equals(payload.pos())) return;
            if (SablePoseHelper.distanceSquared(player.level(), player.position(), payload.pos()) > 64.0) return;

            BlockEntity be = player.level().getBlockEntity(payload.pos());
            if (be instanceof CameraSensorBlockEntity cam) {
                cam.applyConfig(
                        payload.width(),
                        payload.height(),
                        payload.depth(),
                        payload.lateralOffset(),
                        payload.verticalOffset(),
                        payload.floorOcclusion(),
                        payload.scanIntervalTicks()
                );
            }
        });
    }
}
