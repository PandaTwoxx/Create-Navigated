package com.panda.createnavigated.ponder.scenes;

import com.panda.createnavigated.ModBlocks;
import com.panda.createnavigated.ModItems;
import net.createmod.catnip.math.Pointing;
import net.createmod.ponder.api.PonderPalette;
import net.createmod.ponder.api.scene.SceneBuilder;
import net.createmod.ponder.api.scene.SceneBuildingUtil;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.ItemStack;

public class SensorScenes {
    public static void setup(SceneBuilder scene, SceneBuildingUtil util) {
        scene.title("sensors", "Pairing Sensors");
        scene.configureBasePlate(0, 0, 5);
        scene.showBasePlate();

        BlockPos controllerPos = util.grid().at(1, 2, 2);
        BlockPos cameraPos = util.grid().at(1, 1, 0);

        scene.idle(60);
        scene.world().showSection(util.select().fromTo(0, 0, 1, 5, 5, 5), Direction.DOWN);
        scene.overlay().showOutline(
                net.createmod.ponder.api.PonderPalette.OUTPUT,
                "controller_box",
                util.select().position(controllerPos),
                40
        );
        scene.overlay().showText(60)
                .attachKeyFrame()
                .text("Shift-Right Click any sensor on an Onboard Navigation Controller in order to pair it.")
                .pointAt(util.vector().topOf(controllerPos))
                .placeNearTarget();

        scene.idle(120);

        scene.overlay().showText(60)
                .attachKeyFrame()
                .text("Then place it on the contraption")
                .pointAt(util.vector().topOf(controllerPos))
                .placeNearTarget();
        scene.idle(60);

        scene.world().showSection(util.select().position(cameraPos), Direction.UP);

        scene.idle(60);
        scene.overlay().showOutline(
                net.createmod.ponder.api.PonderPalette.OUTPUT,
                "camera_box",
                util.select().position(cameraPos),
                40
        );
        scene.overlay().showText(60)
                .attachKeyFrame()
                .text("Use the sensor's menu in order to adjust its sensing area")
                .pointAt(util.vector().centerOf(cameraPos))
                .placeNearTarget();

        scene.idle(100);
        scene.markAsFinished();
    }

    public static void usage(SceneBuilder scene, SceneBuildingUtil util) {
        scene.title("sensor_usage", "Using Sensors");
        scene.configureBasePlate(0, 0, 5);
        scene.showBasePlate();


        BlockPos controllerPos = util.grid().at(1, 2, 2);
        BlockPos cameraPos = util.grid().at(1, 1, 0);
        BlockPos linkPos = util.grid().at(0, 1, 0);
        ItemStack linkIcon = new ItemStack(ModItems.STORAGE_DISK.get());
        ItemStack routeIcon = new ItemStack(ModItems.ROUTE_PLAN.get());

        scene.idle(60);
        scene.world().showSection(util.select().fromTo(0, 0, 0, 5, 5, 5), Direction.SOUTH);
        scene.overlay().showOutline(
                net.createmod.ponder.api.PonderPalette.OUTPUT,
                "controller_box",
                util.select().position(controllerPos),
                40
        );
        scene.overlay().showControls(
                util.vector().topOf(controllerPos),
                Pointing.DOWN,
                100
        ).withItem(linkIcon);
        scene.overlay().showText(60)
                .text("Insert a storage disk into the storage slot of the Onboard Navigation Controller")
                .pointAt(util.vector().centerOf(controllerPos))
                .placeNearTarget()
                .attachKeyFrame();

        scene.idle(100);

        scene.overlay().showControls(
                util.vector().topOf(controllerPos),
                Pointing.DOWN,
                100
        ).withItem(routeIcon);
        scene.overlay().showText(60)
                .text("Insert a route plan into the storage slot of the Onboard Navigation Controller")
                .pointAt(util.vector().centerOf(controllerPos))
                .placeNearTarget()
                .attachKeyFrame();

        scene.idle(100);

        scene.overlay().showText(100)
                .text("When mapping, the camera sensor will learn the roads and place data into ANY storage disk on the contraption network")
                .pointAt(util.vector().centerOf(cameraPos))
                .placeNearTarget()
                .attachKeyFrame();
        scene.idle(100);

        scene.world().setBlock(cameraPos, ModBlocks.LIDAR_SENSOR.getDefaultState(), true);
        scene.overlay().showOutline(
                net.createmod.ponder.api.PonderPalette.OUTPUT,
                "camera_box",
                util.select().position(cameraPos),
                40
        );
        scene.overlay().showText(100)
                .text("When a LIDAR sensor is paired, it will detect obstacles in front of the rover.")
                .pointAt(util.vector().centerOf(cameraPos))
                .placeNearTarget()
                .attachKeyFrame();
        scene.idle(100);

        scene.world().setBlock(cameraPos, ModBlocks.RADAR_SENSOR.getDefaultState(), true);
        scene.world().showSection(util.select().position(linkPos), Direction.UP);
        scene.idle(50);

        scene.world().setBlock(linkPos, ModBlocks.GIMBAL.getDefaultState(), true);
        scene.overlay().showOutline(
                PonderPalette.GREEN,
                "aim",
                util.select().position(linkPos),
                40
        );
        scene.overlay().showText(50)
                .text("When a radar sensor is paired with an aim assistor, the sable construct will track onto the nearest sable entity")
                .pointAt(util.vector().centerOf(linkPos))
                .placeNearTarget()
                .attachKeyFrame();
        scene.markAsFinished();
    }
}
