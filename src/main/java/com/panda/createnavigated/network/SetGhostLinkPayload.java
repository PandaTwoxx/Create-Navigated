package com.panda.createnavigated.network;

import com.panda.createnavigated.CreateNavigated;
import com.panda.createnavigated.blockentity.OnboardNavControllerBlockEntity;
import com.panda.createnavigated.route.nav.SablePoseHelper;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import org.jetbrains.annotations.NotNull;

public record SetGhostLinkPayload(BlockPos pos, int slotIndex, ItemStack stack) implements CustomPacketPayload {

    public static final Type<SetGhostLinkPayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(CreateNavigated.MODID, "set_ghost_link"));

    public static final StreamCodec<RegistryFriendlyByteBuf, SetGhostLinkPayload> STREAM_CODEC =
            StreamCodec.composite(
                    BlockPos.STREAM_CODEC, SetGhostLinkPayload::pos,
                    ByteBufCodecs.VAR_INT, SetGhostLinkPayload::slotIndex,
                    ItemStack.OPTIONAL_STREAM_CODEC, SetGhostLinkPayload::stack,
                    SetGhostLinkPayload::new
            );

    @Override
    public @NotNull Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(SetGhostLinkPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (!(context.player() instanceof ServerPlayer player)) return;
            if (payload.slotIndex() < 0 || payload.slotIndex() >= OnboardNavControllerBlockEntity.GHOST_LINK_COUNT) return;
            if (SablePoseHelper.distanceSquared(player.level(), player.position(), payload.pos()) > 64.0) return;

            BlockEntity be = player.level().getBlockEntity(payload.pos());
            if (be instanceof OnboardNavControllerBlockEntity controller) {
                controller.setGhostLink(payload.slotIndex(), payload.stack());
            }
        });
    }
}
