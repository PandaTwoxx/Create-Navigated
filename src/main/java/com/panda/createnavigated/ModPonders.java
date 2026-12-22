package com.panda.createnavigated;

import com.panda.createnavigated.ponder.scenes.*;
import com.tterrag.registrate.util.entry.ItemProviderEntry;
import net.createmod.ponder.api.registration.PonderSceneRegistrationHelper;
import net.minecraft.resources.ResourceLocation;

public class ModPonders {

    public static void register(PonderSceneRegistrationHelper<ResourceLocation> helper) {
        PonderSceneRegistrationHelper<ItemProviderEntry<?, ?>> entryHelper =
                helper.withKeyFunction(ItemProviderEntry::getId);

        entryHelper.forComponents(ModBlocks.ONBOARD_NAV_CONTROLLER)
                .addStoryBoard("nav_controller_ponder", NavControllerScenes::setup);

        entryHelper.forComponents(ModBlocks.CAMERA_SENSOR)
                .addStoryBoard("sensor_pairing", SensorScenes::setup)
                .addStoryBoard("sensor_usage", SensorScenes::usage);
        entryHelper.forComponents(ModBlocks.LIDAR_SENSOR)
                .addStoryBoard("sensor_pairing", SensorScenes::setup)
                .addStoryBoard("sensor_usage", SensorScenes::usage);
        entryHelper.forComponents(ModBlocks.RADAR_SENSOR)
                .addStoryBoard("sensor_pairing", SensorScenes::setup)
                .addStoryBoard("sensor_usage", SensorScenes::usage);
        entryHelper.forComponents(ModBlocks.GIMBAL)
                .addStoryBoard("sensor_pairing", SensorScenes::setup)
                .addStoryBoard("sensor_usage", SensorScenes::usage);

        entryHelper.forComponents(ModBlocks.CONTRAPTION_LINK)
                .addStoryBoard("contraption_link", ContraptionLinkScenes::setup);

        entryHelper.forComponents(ModBlocks.NUCLEAR_CORE)
                .addStoryBoard("nuclear_core", NuclearCoreScenes::setup);

        entryHelper.forComponents(ModItems.ROUTE_PLAN)
                .addStoryBoard("route_plan", RoutePlanScenes::setup);
    }
}