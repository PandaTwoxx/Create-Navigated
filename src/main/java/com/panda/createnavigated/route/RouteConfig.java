package com.panda.createnavigated.route;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.panda.createnavigated.blockentity.OnboardNavControllerBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceLocation;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * Route configuration stored on a Route Plan item.
 * Keeps original 6-channel STANDARD mode and adds optional PLANE flight mode.
 */
public record RouteConfig(
        RouteMode mode,
        ControlMode controlMode,
        List<Integer> maxRedstoneLevels,
        List<ResourceLocation> roadBlocks,
        int cruisingAltitude,
        boolean ballisticTrajectory,
        boolean hasDock,
        BlockPos dockPos,
        int arrivalRadius
) {

    public static final int CHANNEL_COUNT = OnboardNavControllerBlockEntity.CHANNEL_COUNT;
    public static final int MAX_ROAD_BLOCKS = 16;
    public static final int DEFAULT_ARRIVAL_RADIUS = 3;
    public static final int MIN_ARRIVAL_RADIUS = 1;
    public static final int MAX_ARRIVAL_RADIUS = 32;

    public static final List<Integer> DEFAULT_REDSTONE_LEVELS = List.of(15, 15, 15, 15, 15, 15);

    public static final RouteConfig DEFAULT = new RouteConfig(
            RouteMode.MODE_2D,
            ControlMode.STANDARD,
            DEFAULT_REDSTONE_LEVELS,
            List.of(),
            100,
            false,
            false,
            BlockPos.ZERO,
            DEFAULT_ARRIVAL_RADIUS
    );

    public static final Codec<RouteConfig> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            RouteMode.CODEC.optionalFieldOf("mode", RouteMode.MODE_2D).forGetter(RouteConfig::mode),
            ControlMode.CODEC.optionalFieldOf("control_mode", ControlMode.STANDARD).forGetter(RouteConfig::controlMode),
            Codec.INT.listOf().optionalFieldOf("max_redstone_levels", DEFAULT_REDSTONE_LEVELS).forGetter(RouteConfig::maxRedstoneLevels),
            ResourceLocation.CODEC.listOf().optionalFieldOf("road_blocks", List.of()).forGetter(RouteConfig::roadBlocks),
            Codec.INT.optionalFieldOf("cruising_altitude", 100).forGetter(RouteConfig::cruisingAltitude),
            Codec.BOOL.optionalFieldOf("ballistic_trajectory", false).forGetter(RouteConfig::ballisticTrajectory),
            Codec.BOOL.optionalFieldOf("has_dock", false).forGetter(RouteConfig::hasDock),
            BlockPos.CODEC.optionalFieldOf("dock_pos", BlockPos.ZERO).forGetter(RouteConfig::dockPos),
            Codec.INT.optionalFieldOf("arrival_radius", DEFAULT_ARRIVAL_RADIUS).forGetter(RouteConfig::arrivalRadius)
    ).apply(instance, RouteConfig::new));

    public static final StreamCodec<RegistryFriendlyByteBuf, RouteConfig> STREAM_CODEC = StreamCodec.of(
            (buf, config) -> {
                buf.writeUtf(config.mode().getSerializedName(), 8);
                buf.writeUtf(config.controlMode().getSerializedName(), 16);
                for (int i = 0; i < CHANNEL_COUNT; i++) {
                    buf.writeVarInt(config.getMaxRedstoneLevel(i));
                }

                int roadCount = Math.min(config.roadBlocks().size(), MAX_ROAD_BLOCKS);
                buf.writeVarInt(roadCount);
                for (int i = 0; i < roadCount; i++) {
                    buf.writeResourceLocation(config.roadBlocks().get(i));
                }

                buf.writeInt(config.cruisingAltitude());
                buf.writeBoolean(config.ballisticTrajectory());
                buf.writeBoolean(config.hasDock());
                buf.writeBlockPos(config.dockPos());
                buf.writeVarInt(config.arrivalRadius());
            },
            buf -> {
                RouteMode mode = RouteMode.fromKey(buf.readUtf(8));
                ControlMode controlMode = ControlMode.fromKey(buf.readUtf(16));
                List<Integer> levels = new ArrayList<>(CHANNEL_COUNT);
                for (int i = 0; i < CHANNEL_COUNT; i++) {
                    levels.add(buf.readVarInt());
                }

                int roadCount = Math.min(Math.max(0, buf.readVarInt()), MAX_ROAD_BLOCKS);
                List<ResourceLocation> roads = new ArrayList<>(roadCount);
                for (int i = 0; i < roadCount; i++) {
                    roads.add(buf.readResourceLocation());
                }

                int cruisingY = buf.readInt();
                boolean ballistic = buf.readBoolean();
                boolean hasDock = buf.readBoolean();
                BlockPos dockPos = buf.readBlockPos();
                int arrivalRadius = buf.readVarInt();

                return new RouteConfig(mode, controlMode, levels, roads, cruisingY, ballistic, hasDock, dockPos, arrivalRadius);
            }
    );

    public RouteConfig {
        mode = mode == null ? RouteMode.MODE_2D : mode;
        controlMode = controlMode == null ? ControlMode.STANDARD : controlMode;

        List<Integer> normalizedLevels = new ArrayList<>(CHANNEL_COUNT);
        for (int i = 0; i < CHANNEL_COUNT; i++) {
            int raw = (maxRedstoneLevels != null && i < maxRedstoneLevels.size() && maxRedstoneLevels.get(i) != null)
                    ? maxRedstoneLevels.get(i)
                    : 15;
            normalizedLevels.add(clampLevel(raw));
        }
        maxRedstoneLevels = List.copyOf(normalizedLevels);

        if (roadBlocks == null || roadBlocks.isEmpty()) {
            roadBlocks = List.of();
        } else {
            Set<ResourceLocation> unique = new LinkedHashSet<>();
            for (ResourceLocation id : roadBlocks) {
                if (id != null && unique.size() < MAX_ROAD_BLOCKS) {
                    unique.add(id);
                }
            }
            roadBlocks = List.copyOf(unique);
        }

        cruisingAltitude = Math.max(-64, Math.min(512, cruisingAltitude));
        dockPos = dockPos == null ? BlockPos.ZERO : dockPos.immutable();
        arrivalRadius = clampArrivalRadius(arrivalRadius);
    }

    public int getMaxRedstoneLevel(int channelIndex) {
        if (channelIndex < 0 || channelIndex >= CHANNEL_COUNT) {
            return 15;
        }
        return maxRedstoneLevels.get(channelIndex);
    }

    public boolean isRoadBlock(ResourceLocation blockId) {
        return blockId != null && roadBlocks.contains(blockId);
    }

    public static int clampLevel(int value) {
        return Math.max(0, Math.min(15, value));
    }

    public static int clampArrivalRadius(int value) {
        return Math.max(MIN_ARRIVAL_RADIUS, Math.min(MAX_ARRIVAL_RADIUS, value));
    }
}
