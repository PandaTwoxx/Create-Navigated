package com.panda.createnavigated;

import net.createmod.ponder.api.registration.PonderTagRegistrationHelper;
import net.minecraft.resources.ResourceLocation;

public class ModPonderTags {

    public static final ResourceLocation NAVIGATION = CreateNavigated.asResource("navigation");
    public static final ResourceLocation NUCLEAR =  CreateNavigated.asResource("nuclear");
    public static final ResourceLocation SENSORS =  CreateNavigated.asResource("sensors");

    public static void register(PonderTagRegistrationHelper<ResourceLocation> helper) {
        helper.registerTag(NAVIGATION)
                .addToIndex()
                .item(ModBlocks.ONBOARD_NAV_CONTROLLER.get(), true, true)
                .title("Navigation & Sensors")
                .description("Controllers, links, gimbals, and sensors for Navigated contraptions")
                .register();

        helper.addToTag(NAVIGATION)
                .add(ModBlocks.ONBOARD_NAV_CONTROLLER.getId())
                .add(ModBlocks.CAMERA_SENSOR.getId())
                .add(ModBlocks.CONTRAPTION_LINK.getId())
                .add(ModBlocks.GIMBAL.getId())
                .add(ModBlocks.LIDAR_SENSOR.getId())
                .add(ModBlocks.RADAR_SENSOR.getId())
                .add(ModBlocks.REMOTE_CONTROLLER.getId())
                .add(ModBlocks.ROUTE_DISPLAY.getId());

        helper.registerTag(NUCLEAR)
                .addToIndex()
                .item(ModBlocks.NUCLEAR_CORE.get(), true, false)
                .title("Nuclear Items")
                .description("Items that harness the power of nuclear energy")
                .register();

        helper.addToTag(NUCLEAR)
                .add(ModBlocks.NUCLEAR_CORE.getId())
                .add(ModBlocks.NUCLEAR_ENGINE.getId())
                .add(ModBlocks.NUCLEAR_GENERATOR.getId());

        helper.registerTag(SENSORS)
                .addToIndex()
                .item(ModBlocks.CAMERA_SENSOR.get(), true, false)
                .title("Sensors")
                .description("Sensors for navigation")
                .register();

        helper.addToTag(SENSORS)
                .add(ModBlocks.CAMERA_SENSOR.getId())
                .add(ModBlocks.GIMBAL.getId())
                .add(ModBlocks.RADAR_SENSOR.getId())
                .add(ModBlocks.LIDAR_SENSOR.getId());
    }
}