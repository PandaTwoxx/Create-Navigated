package com.panda.createnavigated.util;

import com.simibubi.create.AllItems;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.ItemTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/**
 * Helper to detect Create's Wrench or any modded wrench tagged under c:tools/wrench.
 */
public final class WrenchHelper {
    public static final TagKey<Item> WRENCH_TAG =
            ItemTags.create(ResourceLocation.fromNamespaceAndPath("c", "tools/wrench"));

    private WrenchHelper() {}

    public static boolean isWrench(ItemStack stack) {
        return !stack.isEmpty() && (AllItems.WRENCH.isIn(stack) || stack.is(WRENCH_TAG));
    }
}
