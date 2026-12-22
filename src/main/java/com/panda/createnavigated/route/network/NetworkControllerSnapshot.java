package com.panda.createnavigated.route.network;

import com.panda.createnavigated.blockentity.OnboardNavControllerBlockEntity;
import com.panda.createnavigated.blockentity.OnboardNavControllerBlockEntity.RunState;
import com.panda.createnavigated.route.ControlMode;
import com.panda.createnavigated.route.RouteMode;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.Level;

import java.util.ArrayList;
import java.util.List;

/**
 * Lightweight live telemetry snapshot of an Onboard Navigation Controller on a Route Network,
 * synced from server to Route Display and Remote Contraption Controller screens.
 */
public record NetworkControllerSnapshot(
        BlockPos localPos,
        ResourceKey<Level> dimension,
        boolean loaded,
        BlockPos worldPos,
        RunState runState,
        int stepIndex,
        int stepCount,
        String currentStepSummary,
        int[] channelPowers,
        int mapEntries,
        String radarTargetName,
        boolean hasPlan,
        RouteMode mode,
        ControlMode controlMode
) {
    public NetworkControllerSnapshot {
        localPos = localPos.immutable();
        worldPos = worldPos.immutable();
        int[] copy = new int[OnboardNavControllerBlockEntity.CHANNEL_COUNT];
        if (channelPowers != null) {
            System.arraycopy(channelPowers, 0, copy, 0, Math.min(copy.length, channelPowers.length));
        }
        channelPowers = copy;
        currentStepSummary = currentStepSummary == null ? "" : currentStepSummary;
        radarTargetName = radarTargetName == null ? "" : radarTargetName;
        mode = mode == null ? RouteMode.MODE_2D : mode;
        controlMode = controlMode == null ? ControlMode.STANDARD : controlMode;
    }

    public static NetworkControllerSnapshot unloaded(BlockPos localPos, ResourceKey<Level> dimension) {
        return new NetworkControllerSnapshot(
                localPos,
                dimension,
                false,
                localPos,
                RunState.STOPPED,
                0,
                0,
                "Chunk unloaded",
                new int[OnboardNavControllerBlockEntity.CHANNEL_COUNT],
                0,
                "",
                false,
                RouteMode.MODE_2D,
                ControlMode.STANDARD
        );
    }

    public String shortLabel() {
        return "(" + worldPos.getX() + ", " + worldPos.getY() + ", " + worldPos.getZ() + ")";
    }

    public String dimensionShortName() {
        return dimension.location().getPath();
    }

    public boolean matchesNode(BlockPos pos, ResourceKey<Level> dim) {
        return this.localPos.equals(pos) && this.dimension.equals(dim);
    }

    public static final StreamCodec<RegistryFriendlyByteBuf, NetworkControllerSnapshot> STREAM_CODEC = StreamCodec.of(
            (buf, s) -> {
                buf.writeBlockPos(s.localPos());
                buf.writeResourceLocation(s.dimension().location());
                buf.writeBoolean(s.loaded());
                buf.writeBlockPos(s.worldPos());
                buf.writeVarInt(s.runState().ordinal());
                buf.writeVarInt(s.stepIndex());
                buf.writeVarInt(s.stepCount());
                buf.writeUtf(s.currentStepSummary(), 96);
                for (int i = 0; i < OnboardNavControllerBlockEntity.CHANNEL_COUNT; i++) {
                    buf.writeVarInt(s.channelPowers()[i]);
                }
                buf.writeVarInt(s.mapEntries());
                buf.writeUtf(s.radarTargetName(), 64);
                buf.writeBoolean(s.hasPlan());
                buf.writeUtf(s.mode().getSerializedName(), 8);
                buf.writeUtf(s.controlMode().getSerializedName(), 16);
            },
            buf -> {
                BlockPos localPos = buf.readBlockPos();
                ResourceLocation dimId = buf.readResourceLocation();
                ResourceKey<Level> dim = ResourceKey.create(Registries.DIMENSION, dimId);
                boolean loaded = buf.readBoolean();
                BlockPos worldPos = buf.readBlockPos();
                RunState runState = RunState.fromOrdinal(buf.readVarInt());
                int stepIndex = buf.readVarInt();
                int stepCount = buf.readVarInt();
                String stepSummary = buf.readUtf(96);
                int[] powers = new int[OnboardNavControllerBlockEntity.CHANNEL_COUNT];
                for (int i = 0; i < powers.length; i++) {
                    powers[i] = buf.readVarInt();
                }
                int mapEntries = buf.readVarInt();
                String radarName = buf.readUtf(64);
                boolean hasPlan = buf.readBoolean();
                RouteMode mode = RouteMode.fromKey(buf.readUtf(8));
                ControlMode controlMode = ControlMode.fromKey(buf.readUtf(16));
                return new NetworkControllerSnapshot(
                        localPos, dim, loaded, worldPos, runState, stepIndex, stepCount,
                        stepSummary, powers, mapEntries, radarName, hasPlan, mode, controlMode
                );
            }
    );

    public static final StreamCodec<RegistryFriendlyByteBuf, List<NetworkControllerSnapshot>> LIST_STREAM_CODEC = StreamCodec.of(
            (buf, list) -> {
                int count = Math.min(list.size(), 64);
                buf.writeVarInt(count);
                for (int i = 0; i < count; i++) {
                    STREAM_CODEC.encode(buf, list.get(i));
                }
            },
            buf -> {
                int count = Math.min(Math.max(0, buf.readVarInt()), 64);
                List<NetworkControllerSnapshot> list = new ArrayList<>(count);
                for (int i = 0; i < count; i++) {
                    list.add(STREAM_CODEC.decode(buf));
                }
                return list;
            }
    );
}
