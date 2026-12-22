package com.panda.createnavigated.network;

import com.panda.createnavigated.CreateNavigated;
import com.panda.createnavigated.blockentity.GimbalBlockEntity;
import com.panda.createnavigated.blockentity.GimbalBlockEntity.AimMode;
import com.panda.createnavigated.menu.GimbalMenu;
import com.panda.createnavigated.route.nav.SablePoseHelper;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import org.jetbrains.annotations.NotNull;

public record SaveGimbalConfigPayload(
        BlockPos pos,
        String aimModeKey,
        int manualX,
        int manualY,
        int manualZ,
        int toleranceDeg,
        int torqueGain,
        boolean ballisticLead,
        boolean applyTorque
) implements CustomPacketPayload {

    public static final Type<SaveGimbalConfigPayload> TYPE =
            new Type<>(CreateNavigated.asResource("save_gimbal_config"));

    public static final StreamCodec<RegistryFriendlyByteBuf, SaveGimbalConfigPayload> STREAM_CODEC = StreamCodec.of(
            (buf, p) -> {
                buf.writeBlockPos(p.pos());
                buf.writeUtf(p.aimModeKey(), 16);
                buf.writeInt(p.manualX());
                buf.writeInt(p.manualY());
                buf.writeInt(p.manualZ());
                buf.writeVarInt(p.toleranceDeg());
                buf.writeVarInt(p.torqueGain());
                buf.writeBoolean(p.ballisticLead());
                buf.writeBoolean(p.applyTorque());
            },
            buf -> new SaveGimbalConfigPayload(
                    buf.readBlockPos(),
                    buf.readUtf(16),
                    buf.readInt(),
                    buf.readInt(),
                    buf.readInt(),
                    buf.readVarInt(),
                    buf.readVarInt(),
                    buf.readBoolean(),
                    buf.readBoolean()
            )
    );

    @Override
    public @NotNull Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(SaveGimbalConfigPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (!(context.player() instanceof ServerPlayer player)) return;
            if (!(player.containerMenu instanceof GimbalMenu menu)) return;
            if (!menu.blockPos.equals(payload.pos())) return;
            if (SablePoseHelper.distanceSquared(player.level(), player.position(), payload.pos()) > 64.0) return;

            BlockEntity be = player.level().getBlockEntity(payload.pos());
            if (be instanceof GimbalBlockEntity gimbal) {
                gimbal.applyConfig(
                        AimMode.fromKey(payload.aimModeKey()),
                        payload.manualX(),
                        payload.manualY(),
                        payload.manualZ(),
                        payload.toleranceDeg(),
                        payload.torqueGain(),
                        payload.ballisticLead(),
                        payload.applyTorque()
                );
            }
        });
    }
}
