package com.panda.createnavigated;

import com.panda.createnavigated.route.RoutePlanData;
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

    public static void register(IEventBus modEventBus) {
        DATA_COMPONENTS.register(modEventBus);
    }
}
