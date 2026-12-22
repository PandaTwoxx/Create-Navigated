package com.panda.createnavigated.network;

import com.panda.createnavigated.CreateNavigated;
import com.panda.createnavigated.blockentity.RadarSensorBlockEntity;
import com.panda.createnavigated.menu.RadarSensorMenu;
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

public record SaveRadarConfigPayload(
        BlockPos pos,
        int range,
        boolean autoLock,
        int scanIntervalTicks,
        int action
) implements CustomPacketPayload {

    public static final int ACTION_SAVE = 0;
    public static final int ACTION_LOCK = 1;
    public static final int ACTION_CLEAR = 2;

    public static final Type<SaveRadarConfigPayload> TYPE =
            new Type<>(CreateNavigated.asResource("save_radar_config"));

    public static final StreamCodec<RegistryFriendlyByteBuf, SaveRadarConfigPayload> STREAM_CODEC = StreamCodec.of(
            (buf, p) -> {
                buf.writeBlockPos(p.pos());
                buf.writeVarInt(p.range());
                buf.writeBoolean(p.autoLock());
                buf.writeVarInt(p.scanIntervalTicks());
                buf.writeVarInt(p.action());
            },
            buf -> new SaveRadarConfigPayload(
                    buf.readBlockPos(),
                    buf.readVarInt(),
                    buf.readBoolean(),
                    buf.readVarInt(),
                    buf.readVarInt()
            )
    );

    @Override
    public @NotNull Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(SaveRadarConfigPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (!(context.player() instanceof ServerPlayer player)) return;
            if (!(player.containerMenu instanceof RadarSensorMenu menu)) return;
            if (!menu.blockPos.equals(payload.pos())) return;
            if (SablePoseHelper.distanceSquared(player.level(), player.position(), payload.pos()) > 64.0) return;

            BlockEntity be = player.level().getBlockEntity(payload.pos());
            if (be instanceof RadarSensorBlockEntity radar && player.level() instanceof ServerLevel serverLevel) {
                radar.applyConfig(payload.range(), payload.autoLock(), payload.scanIntervalTicks());
                if (payload.action() == ACTION_LOCK) {
                    radar.lockTargetNow(serverLevel);
                } else if (payload.action() == ACTION_CLEAR) {
                    radar.clearTarget(serverLevel);
                }
            }
        });
    }
}
