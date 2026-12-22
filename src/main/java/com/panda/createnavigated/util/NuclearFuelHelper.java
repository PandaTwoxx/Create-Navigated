package com.panda.createnavigated.util;

import com.panda.createnavigated.CreateNavigated;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

import java.util.Set;

/**
 * Soft-dependency helper for identifying Create: New Age nuclear fuel
 * without requiring a hard Maven dependency on Create: New Age.
 */
public final class NuclearFuelHelper {
    public static final int BURN_TICKS_PER_ROD = 1200; // 1 minute at 20 TPS

    public static final TagKey<Item> NUCLEAR_FUEL_TAG =
            TagKey.create(Registries.ITEM, CreateNavigated.asResource("nuclear_fuel"));

    private static final Set<ResourceLocation> KNOWN_FUEL_IDS = Set.of(
            ResourceLocation.fromNamespaceAndPath("create_new_age", "nuclear_fuel")
    );

    private NuclearFuelHelper() {}

    public static boolean isNuclearFuel(ItemStack stack) {
        if (stack.isEmpty()) {
            return false;
        }
        if (stack.is(NUCLEAR_FUEL_TAG)) {
            return true;
        }
        ResourceLocation id = BuiltInRegistries.ITEM.getKey(stack.getItem());
        return KNOWN_FUEL_IDS.contains(id);
    }

    public static String formatDuration(int totalTicks) {
        int totalSeconds = Math.max(0, (int) Math.ceil(totalTicks / 20.0));
        int minutes = totalSeconds / 60;
        int seconds = totalSeconds % 60;
        if (minutes > 0) {
            return minutes + "m " + seconds + "s";
        }
        return seconds + "s";
    }
}
