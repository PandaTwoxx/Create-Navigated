package com.panda.createnavigated.ponder.scenes;

import net.createmod.ponder.api.scene.SceneBuilder;
import net.createmod.ponder.api.scene.SceneBuildingUtil;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;

public class NavControllerScenes {

    public static void setup(SceneBuilder scene, SceneBuildingUtil util) {
        scene.title("onboard_nav_controller", "Setting up the Onboard Navigation Controller");
        scene.configureBasePlate(0, 0, 5);
        scene.showBasePlate();

        BlockPos controllerPos = util.grid().at(1, 2, 2);
        BlockPos linkPos = util.grid().at(0, 1, 0);

        scene.idle(40);
        scene.world().showSection(util.select().position(controllerPos), Direction.DOWN);
        scene.overlay().showText(60)
                .text("Place the Onboard Navigation Controller on a sable contraption with the arrow pointing towards the forward axis.")
                .pointAt(util.vector().centerOf(controllerPos))
                .placeNearTarget();

        scene.idle(120);
        scene.world().showSection(util.select().fromTo(0, 0, 0, 5, 5, 5), Direction.DOWN);
        scene.overlay().showOutline(
                net.createmod.ponder.api.PonderPalette.OUTPUT,
                "controller_box",
                util.select().position(controllerPos),
                40
        );
        scene.overlay().showText(60)
                .attachKeyFrame()
                .text("Open its menu to configure channels and auto-power Redstone Link outputs.")
                .pointAt(util.vector().topOf(controllerPos))
                .placeNearTarget();

        scene.idle(120);
        scene.overlay().showOutline(
                net.createmod.ponder.api.PonderPalette.OUTPUT,
                "link",
                util.select().position(linkPos),
                40
        );
        scene.overlay().showText(60)
                .attachKeyFrame()
                .text("Link each channel in the controller to its corresponding frequency EXCEPT if your rover does not support flying")
                .pointAt(util.vector().centerOf(linkPos))
                .placeNearTarget();

        scene.idle(100);
        scene.markAsFinished();
    }
}