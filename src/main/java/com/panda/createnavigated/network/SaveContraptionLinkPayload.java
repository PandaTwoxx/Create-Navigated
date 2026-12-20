package com.panda.createnavigated.network;

import com.panda.createnavigated.CreateNavigated;
import com.panda.createnavigated.blockentity.ContraptionLinkBlockEntity;
import com.panda.createnavigated.route.nav.SablePoseHelper;
import com.panda.createnavigated.menu.ContraptionLinkMenu;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.UUID;

public record SaveContraptionLinkPayload(
        BlockPos pos,
        Action action,
        @Nullable UUID targetNetworkId,
        String networkName
) implements CustomPacketPayload {

    public enum Action {
        CREATE,
        JOIN,
        RENAME,
        UNLINK
    }

    public static final Type<SaveContraptionLinkPayload> TYPE =
            new Type<>(CreateNavigated.asResource("save_contraption_link"));

    public static final StreamCodec<RegistryFriendlyByteBuf, SaveContraptionLinkPayload> STREAM_CODEC = StreamCodec.of(
            (buf, payload) -> {
                buf.writeBlockPos(payload.pos());
                buf.writeEnum(payload.action());
                buf.writeBoolean(payload.targetNetworkId() != null);
                if (payload.targetNetworkId() != null) {
                    buf.writeUUID(payload.targetNetworkId());
                }
                buf.writeUtf(payload.networkName() == null ? "" : payload.networkName(), 64);
            },
            buf -> {
                BlockPos pos = buf.readBlockPos();
                Action action = buf.readEnum(Action.class);
                UUID id = buf.readBoolean() ? buf.readUUID() : null;
                String name = buf.readUtf(64);
                return new SaveContraptionLinkPayload(pos, action, id, name);
            }
    );

    @Override
    public @NotNull Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(SaveContraptionLinkPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (!(context.player() instanceof ServerPlayer player)) return;
            if (!(player.containerMenu instanceof ContraptionLinkMenu menu)) return;
            if (!menu.blockPos.equals(payload.pos())) return;
            if (SablePoseHelper.distanceSquared(player.level(), player.position(), payload.pos()) > 64.0) return;

            BlockEntity be = player.level().getBlockEntity(payload.pos());
            if (!(be instanceof ContraptionLinkBlockEntity link)) return;

            switch (payload.action()) {
                case CREATE -> link.createAndBindNetwork(payload.networkName());
                case JOIN -> {
                    if (payload.targetNetworkId() != null) {
                        link.joinNetwork(payload.targetNetworkId());
                    }
                }
                case RENAME -> link.renameCurrentNetwork(payload.networkName());
                case UNLINK -> link.unlinkNetwork();
            }
        });
    }
}
