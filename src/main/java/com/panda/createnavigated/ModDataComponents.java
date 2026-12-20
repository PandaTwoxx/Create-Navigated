package com.panda.createnavigated;

import com.panda.createnavigated.route.RoutePlanData;
import com.panda.createnavigated.route.network.BoundNetworkData;
import com.panda.createnavigated.storage.StorageDiskData;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.Registries;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public class ModDataComponents {

    public static final DeferredRegister.DataComponents DATA_COMPONENTS =
            DeferredRegister.createDataComponents(Registries.DATA_COMPONENT_TYPE, CreateNavigated.MODID);

    public static final DeferredHolder<DataComponentType<?>, DataComponentType<RoutePlanData>> ROUTE_PLAN_DATA =
            DATA_COMPONENTS.registerComponentType("route_plan_data", builder -> builder
                    .persistent(RoutePlanData.CODEC)
                    .networkSynchronized(RoutePlanData.STREAM_CODEC));

    public static final DeferredHolder<DataComponentType<?>, DataComponentType<BoundNetworkData>> BOUND_ROUTE_NETWORK =
            DATA_COMPONENTS.registerComponentType("bound_route_network", builder -> builder
                    .persistent(BoundNetworkData.CODEC)
                    .networkSynchronized(BoundNetworkData.STREAM_CODEC));

    public static final DeferredHolder<DataComponentType<?>, DataComponentType<StorageDiskData>> STORAGE_DISK_DATA =
            DATA_COMPONENTS.registerComponentType("storage_disk_data", builder -> builder
                    .persistent(StorageDiskData.CODEC)
                    .networkSynchronized(StorageDiskData.STREAM_CODEC));

    public static final DeferredHolder<DataComponentType<?>, DataComponentType<BlockPos>> LINKED_CONTROLLER_POS =
            DATA_COMPONENTS.registerComponentType("linked_controller_pos", builder -> builder
                    .persistent(BlockPos.CODEC)
                    .networkSynchronized(BlockPos.STREAM_CODEC));

    public static void register(IEventBus modEventBus) {
        DATA_COMPONENTS.register(modEventBus);
    }
}
