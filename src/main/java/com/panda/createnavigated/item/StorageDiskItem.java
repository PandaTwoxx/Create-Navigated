package com.panda.createnavigated.item;

import com.panda.createnavigated.ModDataComponents;
import com.panda.createnavigated.storage.StorageDiskData;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import org.jetbrains.annotations.NotNull;

import java.util.List;

/**
 * Storage Disk item holding up to 1,000 deduplicated map entries learned by sensors (Issue #5).
 */
public class StorageDiskItem extends Item {

    public StorageDiskItem(Properties properties) {
        super(properties);
    }

    public static StorageDiskData getData(ItemStack stack) {
        return stack.getOrDefault(ModDataComponents.STORAGE_DISK_DATA.get(), StorageDiskData.EMPTY);
    }

    public static void setData(ItemStack stack, StorageDiskData data) {
        stack.set(ModDataComponents.STORAGE_DISK_DATA.get(), data);
    }

    @Override
    public void appendHoverText(@NotNull ItemStack stack, @NotNull TooltipContext context, @NotNull List<Component> tooltip, @NotNull TooltipFlag flag) {
        StorageDiskData data = getData(stack);
        ChatFormatting color = data.isFull() ? ChatFormatting.RED : ChatFormatting.AQUA;
        tooltip.add(Component.translatable("tooltip.createnavigated.storage_disk.usage", data.size(), StorageDiskData.MAX_ENTRIES)
                .withStyle(color));
        super.appendHoverText(stack, context, tooltip, flag);
    }
}
