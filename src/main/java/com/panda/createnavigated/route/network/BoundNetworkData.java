package com.panda.createnavigated.route.network;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;

import java.util.UUID;

/**
 * Data Component stored on a ContraptionLinkItem when bound to a Route Network
 * (Create Stock Link / Display Link workflow).
 */
public record BoundNetworkData(UUID networkId, String networkName) {

    public static final Codec<BoundNetworkData> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            UUIDUtil.CODEC.fieldOf("network_id").forGetter(BoundNetworkData::networkId),
            Codec.STRING.optionalFieldOf("network_name", "").forGetter(BoundNetworkData::networkName)
    ).apply(instance, BoundNetworkData::new));

    public static final StreamCodec<RegistryFriendlyByteBuf, BoundNetworkData> STREAM_CODEC = StreamCodec.of(
            (buf, data) -> {
                buf.writeUUID(data.networkId());
                buf.writeUtf(data.networkName(), 64);
            },
            buf -> new BoundNetworkData(buf.readUUID(), buf.readUtf(64))
    );

    public BoundNetworkData {
        networkName = networkName == null ? "" : networkName.trim();
    }

    public String shortId() {
        return networkId.toString().substring(0, 8);
    }

    public String displayName() {
        return networkName.isBlank() ? shortId() : networkName + " (" + shortId() + ")";
    }
}
