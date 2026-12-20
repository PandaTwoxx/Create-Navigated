package com.panda.createnavigated.storage;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Data Component payload stored on a Storage Disk item (Issue #5).
 * Holds up to 1,000 deduplicated (BlockPos, blockId, solid) entries.
 */
public record StorageDiskData(List<MapEntry> entries) {

    public static final int MAX_ENTRIES = 1000;
    public static final StorageDiskData EMPTY = new StorageDiskData(List.of());

    public record MapEntry(BlockPos pos, ResourceLocation blockId, boolean solid) {
        public static final Codec<MapEntry> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                BlockPos.CODEC.fieldOf("pos").forGetter(MapEntry::pos),
                ResourceLocation.CODEC.fieldOf("block_id").forGetter(MapEntry::blockId),
                Codec.BOOL.optionalFieldOf("solid", true).forGetter(MapEntry::solid)
        ).apply(instance, MapEntry::new));

        public static final StreamCodec<RegistryFriendlyByteBuf, MapEntry> STREAM_CODEC = StreamCodec.of(
                (buf, entry) -> {
                    buf.writeBlockPos(entry.pos());
                    buf.writeResourceLocation(entry.blockId());
                    buf.writeBoolean(entry.solid());
                },
                buf -> new MapEntry(
                        buf.readBlockPos(),
                        buf.readResourceLocation(),
                        buf.readBoolean()
                )
        );

        public MapEntry {
            pos = pos.immutable();
        }
    }

    public static final Codec<StorageDiskData> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            MapEntry.CODEC.listOf().optionalFieldOf("entries", List.of()).forGetter(StorageDiskData::entries)
    ).apply(instance, StorageDiskData::new));

    public static final StreamCodec<RegistryFriendlyByteBuf, StorageDiskData> STREAM_CODEC = StreamCodec.of(
            (buf, data) -> {
                int count = Math.min(data.entries().size(), MAX_ENTRIES);
                buf.writeVarInt(count);
                for (int i = 0; i < count; i++) {
                    MapEntry.STREAM_CODEC.encode(buf, data.entries().get(i));
                }
            },
            buf -> {
                int count = Math.min(Math.max(0, buf.readVarInt()), MAX_ENTRIES);
                List<MapEntry> list = new ArrayList<>(count);
                for (int i = 0; i < count; i++) {
                    list.add(MapEntry.STREAM_CODEC.decode(buf));
                }
                return new StorageDiskData(list);
            }
    );

    public StorageDiskData {
        if (entries == null || entries.isEmpty()) {
            entries = List.of();
        } else {
            Map<BlockPos, MapEntry> dedup = new LinkedHashMap<>();
            for (MapEntry entry : entries) {
                if (entry != null && dedup.size() < MAX_ENTRIES) {
                    dedup.put(entry.pos(), entry);
                }
            }
            entries = List.copyOf(dedup.values());
        }
    }

    public int size() {
        return entries.size();
    }

    public boolean isFull() {
        return entries.size() >= MAX_ENTRIES;
    }

    public boolean contains(BlockPos pos) {
        return getEntry(pos) != null;
    }

    public @Nullable MapEntry getEntry(BlockPos pos) {
        for (MapEntry entry : entries) {
            if (entry.pos().equals(pos)) {
                return entry;
            }
        }
        return null;
    }

    public boolean isSolid(BlockPos pos) {
        MapEntry entry = getEntry(pos);
        return entry != null && entry.solid();
    }

    public @Nullable ResourceLocation getBlockId(BlockPos pos) {
        MapEntry entry = getEntry(pos);
        return entry != null ? entry.blockId() : null;
    }

    /**
     * Returns a new StorageDiskData with the entry added if not already present and under MAX_ENTRIES.
     */
    public StorageDiskData withEntry(BlockPos pos, ResourceLocation blockId, boolean solid) {
        BlockPos immutable = pos.immutable();
        Map<BlockPos, MapEntry> map = new LinkedHashMap<>();
        for (MapEntry existing : entries) {
            map.put(existing.pos(), existing);
        }
        if (map.containsKey(immutable)) {
            return this;
        }
        if (map.size() >= MAX_ENTRIES) {
            return this;
        }
        map.put(immutable, new MapEntry(immutable, blockId, solid));
        return new StorageDiskData(List.copyOf(map.values()));
    }

    /**
     * Merges another list of entries up to MAX_ENTRIES, skipping duplicates.
     */
    public StorageDiskData merge(List<MapEntry> incoming) {
        if (incoming == null || incoming.isEmpty() || isFull()) {
            return this;
        }
        Map<BlockPos, MapEntry> map = new LinkedHashMap<>();
        for (MapEntry existing : entries) {
            map.put(existing.pos(), existing);
        }
        boolean changed = false;
        for (MapEntry entry : incoming) {
            if (map.size() >= MAX_ENTRIES) break;
            if (entry != null && !map.containsKey(entry.pos())) {
                map.put(entry.pos(), entry);
                changed = true;
            }
        }
        return changed ? new StorageDiskData(List.copyOf(map.values())) : this;
    }
}
