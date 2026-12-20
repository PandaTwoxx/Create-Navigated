package com.panda.createnavigated.route.network;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.Level;

/**
 * Persistent identifier for a single node registered inside a Route Network.
 */
public record NetworkNode(BlockPos pos, ResourceKey<Level> dimension, RouteNetworkNodeType nodeType) {

    public NetworkNode {
        pos = pos.immutable();
    }

    public CompoundTag save() {
        CompoundTag tag = new CompoundTag();
        tag.putLong("Pos", pos.asLong());
        tag.putString("Dimension", dimension.location().toString());
        tag.putString("Type", nodeType.key());
        return tag;
    }

    public static NetworkNode load(CompoundTag tag) {
        BlockPos pos = BlockPos.of(tag.getLong("Pos"));
        ResourceLocation dimId = ResourceLocation.tryParse(tag.getString("Dimension"));
        ResourceKey<Level> dim = dimId != null
                ? ResourceKey.create(Registries.DIMENSION, dimId)
                : Level.OVERWORLD;
        RouteNetworkNodeType type = RouteNetworkNodeType.fromKey(tag.getString("Type"));
        return new NetworkNode(pos, dim, type);
    }
}
