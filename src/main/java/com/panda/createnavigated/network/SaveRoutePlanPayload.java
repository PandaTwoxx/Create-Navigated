package com.panda.createnavigated.network;

import com.panda.createnavigated.CreateNavigated;
import com.panda.createnavigated.item.RoutePlanItem;
import com.panda.createnavigated.menu.RoutePlanMenu;
import com.panda.createnavigated.route.RoutePlanData;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import org.jetbrains.annotations.NotNull;

public record SaveRoutePlanPayload(
        InteractionHand hand,
        RoutePlanData data
) implements CustomPacketPayload {

    public static final Type<SaveRoutePlanPayload> TYPE =
            new Type<>(CreateNavigated.asResource("save_route_plan"));

    public static final StreamCodec<RegistryFriendlyByteBuf, SaveRoutePlanPayload> STREAM_CODEC = StreamCodec.of(
            (buf, payload) -> {
                buf.writeEnum(payload.hand());
                RoutePlanData.STREAM_CODEC.encode(buf, payload.data());
            },
            buf -> new SaveRoutePlanPayload(
                    buf.readEnum(InteractionHand.class),
                    RoutePlanData.STREAM_CODEC.decode(buf)
            )
    );

    @Override
    public @NotNull Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(SaveRoutePlanPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (!(context.player() instanceof ServerPlayer player)) {
                return;
            }
            if (!(player.containerMenu instanceof RoutePlanMenu menu)) {
                return;
            }
            if (menu.getHand() != payload.hand()) {
                return;
            }

            ItemStack held = player.getItemInHand(payload.hand());
            if (held.getItem() instanceof RoutePlanItem) {
                RoutePlanItem.setData(held, payload.data());
                player.containerMenu.broadcastChanges();
            }
        });
    }
}
