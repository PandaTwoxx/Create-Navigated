package com.panda.createnavigated.network;

import com.panda.createnavigated.CreateNavigated;
import com.panda.createnavigated.blockentity.OnboardNavControllerBlockEntity;
import com.panda.createnavigated.menu.NavControllerMenu;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import org.jetbrains.annotations.NotNull;

public record SetGhostLinkPayload(
        BlockPos pos,
        int ghostIndex,
        ItemStack item
) implements CustomPacketPayload {

    public static final Type<SetGhostLinkPayload> TYPE =
            new Type<>(CreateNavigated.asResource("set_ghost_link"));

    public static final StreamCodec<RegistryFriendlyByteBuf, SetGhostLinkPayload> STREAM_CODEC =
            StreamCodec.composite(
                    BlockPos.STREAM_CODEC, SetGhostLinkPayload::pos,
                    ByteBufCodecs.VAR_INT, SetGhostLinkPayload::ghostIndex,
                    ItemStack.OPTIONAL_STREAM_CODEC, SetGhostLinkPayload::item,
                    SetGhostLinkPayload::new
            );

    @Override
    public @NotNull Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(SetGhostLinkPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (!(context.player() instanceof ServerPlayer player)) return;
            if (!(player.containerMenu instanceof NavControllerMenu menu)) return;
            if (menu.blockEntity == null || !menu.blockEntity.getBlockPos().equals(payload.pos())) return;
            if (payload.ghostIndex() < 0 || payload.ghostIndex() >= OnboardNavControllerBlockEntity.GHOST_LINK_COUNT) return;
            if (player.distanceToSqr(payload.pos().getCenter()) > 64.0) return;

            BlockEntity be = player.level().getBlockEntity(payload.pos());
            if (be instanceof OnboardNavControllerBlockEntity controller) {
                ItemStack normalized = payload.item().isEmpty() ? ItemStack.EMPTY : payload.item().copyWithCount(1);
                controller.setGhostLink(payload.ghostIndex(), normalized);
            }
        });
    }
}