package com.panda.createnavigated.route;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;

import java.util.ArrayList;
import java.util.List;

/**
 * Root Data Component record stored on RoutePlanItem.
 */
public record RoutePlanData(
        RouteConfig config,
        List<RouteInstruction> instructions
) {

    public static final int MAX_INSTRUCTIONS = 64;

    public static final RoutePlanData DEFAULT = new RoutePlanData(RouteConfig.DEFAULT, List.of());

    public static final Codec<RoutePlanData> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            RouteConfig.CODEC.optionalFieldOf("config", RouteConfig.DEFAULT).forGetter(RoutePlanData::config),
            RouteInstruction.CODEC.listOf().optionalFieldOf("instructions", List.of()).forGetter(RoutePlanData::instructions)
    ).apply(instance, RoutePlanData::new));

    public static final StreamCodec<RegistryFriendlyByteBuf, RoutePlanData> STREAM_CODEC = StreamCodec.of(
            (buf, data) -> {
                RouteConfig.STREAM_CODEC.encode(buf, data.config());
                int count = Math.min(data.instructions().size(), MAX_INSTRUCTIONS);
                buf.writeVarInt(count);
                for (int i = 0; i < count; i++) {
                    RouteInstruction.STREAM_CODEC.encode(buf, data.instructions().get(i));
                }
            },
            buf -> {
                RouteConfig config = RouteConfig.STREAM_CODEC.decode(buf);
                int count = Math.min(Math.max(0, buf.readVarInt()), MAX_INSTRUCTIONS);
                List<RouteInstruction> instructions = new ArrayList<>(count);
                for (int i = 0; i < count; i++) {
                    instructions.add(RouteInstruction.STREAM_CODEC.decode(buf));
                }
                return new RoutePlanData(config, instructions);
            }
    );

    public RoutePlanData {
        config = config == null ? RouteConfig.DEFAULT : config;
        if (instructions == null || instructions.isEmpty()) {
            instructions = List.of();
        } else if (instructions.size() > MAX_INSTRUCTIONS) {
            instructions = List.copyOf(instructions.subList(0, MAX_INSTRUCTIONS));
        } else {
            instructions = List.copyOf(instructions);
        }
    }
}
