package com.panda.createnavigated.network;

import com.panda.createnavigated.CreateNavigated;
import com.panda.createnavigated.blockentity.RemoteContraptionControllerBlockEntity;
import com.panda.createnavigated.menu.RemoteContraptionControllerMenu;
import com.panda.createnavigated.route.nav.SablePoseHelper;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import org.jetbrains.annotations.NotNull;

/**
 * Serverbound command packet from Remote Contraption Controller screens to control
 * individual or all Onboard Navigation Controllers on the bound Route Network.
 */
public record RemoteControllerActionPayload(
        BlockPos pos,
        BlockPos targetPos,
        ResourceKey<Level> targetDim,
        int action,
        int driveChannel,
        int driveStrength
) implements CustomPacketPayload {

    public static final int ACTION_REFRESH = 0;
    public static final int ACTION_START = 1;
    public static final int ACTION_PAUSE = 2;
    public static final int ACTION_STOP = 3;
    public static final int ACTION_START_ALL = 4;
    public static final int ACTION_STOP_ALL = 5;
    public static final int ACTION_PUSH_PLAN = 6;
    public static final int ACTION_PUSH_ALL = 7;
    public static final int ACTION_PULL_PLAN = 8;
    public static final int ACTION_DRIVE = 9;

    public static final Type<RemoteControllerActionPayload> TYPE =
            new Type<>(CreateNavigated.asResource("remote_controller_action"));

    public static final StreamCodec<RegistryFriendlyByteBuf, RemoteControllerActionPayload> STREAM_CODEC = StreamCodec.of(
            (buf, p) -> {
                buf.writeBlockPos(p.pos());
                buf.writeBlockPos(p.targetPos());
                buf.writeResourceLocation(p.targetDim().location());
                buf.writeVarInt(p.action());
                buf.writeInt(p.driveChannel());
                buf.writeVarInt(p.driveStrength());
            },
            buf -> new RemoteControllerActionPayload(
                    buf.readBlockPos(),
                    buf.readBlockPos(),
                    ResourceKey.create(Registries.DIMENSION, buf.readResourceLocation()),
                    buf.readVarInt(),
                    buf.readInt(),
                    buf.readVarInt()
            )
    );

    @Override
    public @NotNull Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(RemoteControllerActionPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (!(context.player() instanceof ServerPlayer player)) return;
            if (!(player.containerMenu instanceof RemoteContraptionControllerMenu menu)) return;
            if (!menu.blockPos.equals(payload.pos())) return;
            if (SablePoseHelper.distanceSquared(player.level(), player.position(), payload.pos()) > 64.0) return;

            BlockEntity be = player.level().getBlockEntity(payload.pos());
            if (be instanceof RemoteContraptionControllerBlockEntity remote && player.level() instanceof ServerLevel serverLevel) {
                remote.handleRemoteAction(
                        serverLevel,
                        player,
                        payload.targetPos(),
                        payload.targetDim(),
                        payload.action(),
                        payload.driveChannel(),
                        payload.driveStrength()
                );
            }
        });
    }
}
