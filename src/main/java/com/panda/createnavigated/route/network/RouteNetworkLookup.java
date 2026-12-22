package com.panda.createnavigated.route.network;

import com.panda.createnavigated.blockentity.OnboardNavControllerBlockEntity;
import com.panda.createnavigated.network.SyncNetworkControllersPayload;
import com.panda.createnavigated.route.network.RouteNetworkSavedData.NetworkRecord;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Shared server-side helpers for querying and syncing OnboardNavControllerBlockEntity
 * nodes belonging to a Route Network across loaded chunks and dimensions.
 */
public final class RouteNetworkLookup {

    private RouteNetworkLookup() {}

    public static String resolveNetworkName(ServerLevel level, @Nullable UUID networkId) {
        if (networkId == null) return "";
        NetworkRecord rec = RouteNetworkSavedData.get(level).getNetwork(networkId);
        return rec != null ? rec.getName() : "";
    }

    public static List<NetworkControllerSnapshot> collectSnapshots(ServerLevel level, @Nullable UUID networkId) {
        if (networkId == null) return List.of();
        RouteNetworkSavedData data = RouteNetworkSavedData.get(level);
        List<NetworkNode> nodes = data.getNodesByType(networkId, RouteNetworkNodeType.ONBOARD_CONTROLLER);
        if (nodes.isEmpty()) return List.of();

        MinecraftServer server = level.getServer();
        List<NetworkControllerSnapshot> snapshots = new ArrayList<>(nodes.size());
        for (NetworkNode node : nodes) {
            ServerLevel targetLevel = server.getLevel(node.dimension());
            if (targetLevel != null && targetLevel.isLoaded(node.pos())) {
                BlockEntity be = targetLevel.getBlockEntity(node.pos());
                if (be instanceof OnboardNavControllerBlockEntity controller) {
                    snapshots.add(controller.buildNetworkSnapshot(targetLevel));
                    continue;
                }
            }
            snapshots.add(NetworkControllerSnapshot.unloaded(node.pos(), node.dimension()));
        }
        return snapshots;
    }

    public static @Nullable OnboardNavControllerBlockEntity findLoadedController(
            ServerLevel level,
            @Nullable UUID networkId,
            BlockPos targetPos,
            ResourceKey<Level> targetDim
    ) {
        if (networkId == null) return null;
        RouteNetworkSavedData data = RouteNetworkSavedData.get(level);
        List<NetworkNode> nodes = data.getNodesByType(networkId, RouteNetworkNodeType.ONBOARD_CONTROLLER);
        for (NetworkNode node : nodes) {
            if (node.pos().equals(targetPos) && node.dimension().equals(targetDim)) {
                ServerLevel targetLevel = level.getServer().getLevel(targetDim);
                if (targetLevel != null && targetLevel.isLoaded(targetPos)) {
                    BlockEntity be = targetLevel.getBlockEntity(targetPos);
                    if (be instanceof OnboardNavControllerBlockEntity controller) {
                        return controller;
                    }
                }
                return null;
            }
        }
        return null;
    }

    public static List<OnboardNavControllerBlockEntity> findAllLoadedControllers(ServerLevel level, @Nullable UUID networkId) {
        if (networkId == null) return List.of();
        RouteNetworkSavedData data = RouteNetworkSavedData.get(level);
        List<NetworkNode> nodes = data.getNodesByType(networkId, RouteNetworkNodeType.ONBOARD_CONTROLLER);
        MinecraftServer server = level.getServer();
        List<OnboardNavControllerBlockEntity> result = new ArrayList<>();
        for (NetworkNode node : nodes) {
            ServerLevel targetLevel = server.getLevel(node.dimension());
            if (targetLevel != null && targetLevel.isLoaded(node.pos())) {
                BlockEntity be = targetLevel.getBlockEntity(node.pos());
                if (be instanceof OnboardNavControllerBlockEntity controller) {
                    result.add(controller);
                }
            }
        }
        return result;
    }

    public static SyncNetworkControllersPayload buildSyncPayload(ServerLevel level, BlockPos hostPos, @Nullable UUID networkId) {
        String name = resolveNetworkName(level, networkId);
        List<NetworkControllerSnapshot> snapshots = collectSnapshots(level, networkId);
        return new SyncNetworkControllersPayload(hostPos, networkId, name, snapshots);
    }

    public static void sendSyncToPlayer(ServerPlayer player, ServerLevel level, BlockPos hostPos, @Nullable UUID networkId) {
        PacketDistributor.sendToPlayer(player, buildSyncPayload(level, hostPos, networkId));
    }
}
