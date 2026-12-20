package com.panda.createnavigated.route.network;

import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * World-level SavedData (stored on the Overworld) tracking all Route Networks,
 * their human-readable names, and their bound nodes (Issue #3).
 *
 * Future Issue #5 (Storage Disk): attach shared map storage (up to 1000 blocks,
 * deduplicated per network) onto NetworkRecord below.
 */
public class RouteNetworkSavedData extends SavedData {

    private static final String DATA_NAME = "createnavigated_route_networks";

    public static final Factory<RouteNetworkSavedData> FACTORY = new Factory<>(
            RouteNetworkSavedData::new,
            RouteNetworkSavedData::load,
            null
    );

    public record NetworkSummary(UUID id, String name, int nodeCount) {}

    public static class NetworkRecord {
        private final UUID id;
        private String name;
        private final Set<NetworkNode> nodes = new LinkedHashSet<>();

        // Placeholder for Issue #5 (Storage Disk): shared obstacle/road-path map data per network.

        public NetworkRecord(UUID id, String name) {
            this.id = id;
            this.name = normalizeName(name, id);
        }

        public UUID getId() {
            return id;
        }

        public String getName() {
            return name;
        }

        public void setName(String name) {
            this.name = normalizeName(name, id);
        }

        public Set<NetworkNode> getNodes() {
            return Collections.unmodifiableSet(nodes);
        }

        public void addNode(NetworkNode node) {
            nodes.add(node);
        }

        public void removeNode(NetworkNode node) {
            nodes.remove(node);
        }

        public List<NetworkNode> getNodesByType(RouteNetworkNodeType type) {
            return nodes.stream().filter(n -> n.nodeType() == type).toList();
        }

        public NetworkSummary toSummary() {
            return new NetworkSummary(id, name, nodes.size());
        }

        private static String normalizeName(String raw, UUID fallbackId) {
            if (raw == null || raw.isBlank()) {
                return "Network-" + fallbackId.toString().substring(0, 6);
            }
            String trimmed = raw.trim();
            return trimmed.length() > 48 ? trimmed.substring(0, 48) : trimmed;
        }

        public CompoundTag save() {
            CompoundTag tag = new CompoundTag();
            tag.putUUID("Id", id);
            tag.putString("Name", name);
            ListTag nodeList = new ListTag();
            for (NetworkNode node : nodes) {
                nodeList.add(node.save());
            }
            tag.put("Nodes", nodeList);
            return tag;
        }

        public static NetworkRecord load(CompoundTag tag) {
            UUID id = tag.getUUID("Id");
            NetworkRecord rec = new NetworkRecord(id, tag.getString("Name"));
            ListTag nodeList = tag.getList("Nodes", Tag.TAG_COMPOUND);
            for (Tag raw : nodeList) {
                rec.nodes.add(NetworkNode.load((CompoundTag) raw));
            }
            return rec;
        }
    }

    private final Map<UUID, NetworkRecord> networks = new LinkedHashMap<>();

    public RouteNetworkSavedData() {}

    public static RouteNetworkSavedData get(ServerLevel level) {
        ServerLevel overworld = level.getServer().overworld();
        return overworld.getDataStorage().computeIfAbsent(FACTORY, DATA_NAME);
    }

    public static RouteNetworkSavedData load(CompoundTag tag, HolderLookup.Provider registries) {
        RouteNetworkSavedData data = new RouteNetworkSavedData();
        ListTag list = tag.getList("Networks", Tag.TAG_COMPOUND);
        for (Tag raw : list) {
            NetworkRecord rec = NetworkRecord.load((CompoundTag) raw);
            data.networks.put(rec.getId(), rec);
        }
        return data;
    }

    @Override
    public @NotNull CompoundTag save(@NotNull CompoundTag tag, HolderLookup.@NotNull Provider registries) {
        ListTag list = new ListTag();
        for (NetworkRecord rec : networks.values()) {
            list.add(rec.save());
        }
        tag.put("Networks", list);
        return tag;
    }

    public NetworkRecord createNetwork(String name) {
        UUID id = UUID.randomUUID();
        NetworkRecord rec = new NetworkRecord(id, name);
        networks.put(id, rec);
        setDirty();
        return rec;
    }

    public @Nullable NetworkRecord getNetwork(@Nullable UUID id) {
        if (id == null) return null;
        return networks.get(id);
    }

    public boolean renameNetwork(UUID id, String newName) {
        NetworkRecord rec = networks.get(id);
        if (rec == null) return false;
        rec.setName(newName);
        setDirty();
        return true;
    }

    public NetworkRecord joinNetwork(UUID id, String fallbackName, NetworkNode node) {
        NetworkRecord rec = networks.computeIfAbsent(id, k -> new NetworkRecord(k, fallbackName));
        rec.addNode(node);
        setDirty();
        return rec;
    }

    public void leaveNetwork(@Nullable UUID id, NetworkNode node) {
        if (id == null) return;
        NetworkRecord rec = networks.get(id);
        if (rec == null) return;
        rec.removeNode(node);
        if (rec.nodes.isEmpty()) {
            networks.remove(id);
        }
        setDirty();
    }

    public Collection<NetworkRecord> listNetworks() {
        return Collections.unmodifiableCollection(networks.values());
    }

    public List<NetworkSummary> listSummaries() {
        List<NetworkSummary> out = new ArrayList<>(networks.size());
        for (NetworkRecord rec : networks.values()) {
            out.add(rec.toSummary());
        }
        return out;
    }

    public List<NetworkNode> getNodesByType(UUID networkId, RouteNetworkNodeType type) {
        NetworkRecord rec = networks.get(networkId);
        return rec != null ? rec.getNodesByType(type) : List.of();
    }
}
