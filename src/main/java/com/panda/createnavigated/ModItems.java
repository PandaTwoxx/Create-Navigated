package com.panda.createnavigated;

import com.panda.createnavigated.item.RoutePlanItem;
import com.panda.createnavigated.item.StorageDiskItem;
import com.tterrag.registrate.util.entry.ItemEntry;
import net.minecraft.world.item.Item;

public class ModItems {
    public static final ItemEntry<RoutePlanItem> ROUTE_PLAN = CreateNavigated.REGISTRATE
            .item("route_plan", RoutePlanItem::new)
            .properties(p -> p.stacksTo(1))
            .register();

    public static final ItemEntry<StorageDiskItem> STORAGE_DISK = CreateNavigated.REGISTRATE
            .item("storage_disk", StorageDiskItem::new)
            .properties(p -> p.stacksTo(1))
            .register();

    public static final ItemEntry<Item> NAVIGATION_MECHANISM = CreateNavigated.REGISTRATE
            .item("navigation_mechanism", Item::new)
            .register();

    public static void register() {}
}
