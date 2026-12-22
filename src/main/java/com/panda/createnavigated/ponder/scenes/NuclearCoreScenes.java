package com.panda.createnavigated.ponder.scenes;

import net.createmod.ponder.api.PonderPalette;
import net.createmod.ponder.api.scene.SceneBuilder;
import net.createmod.ponder.api.scene.SceneBuildingUtil;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;

public class NuclearCoreScenes {
    public static void setup(SceneBuilder scene, SceneBuildingUtil util) {
        scene.title("nuclear", "About the Nuclear Core");
        scene.configureBasePlate(0, 0, 7);
        scene.showBasePlate();

        BlockPos corePos = util.grid().at(2, 1, 3);

        scene.world().showSection(util.select().fromTo(0, 0, 0, 10, 10, 10), Direction.EAST);
        scene.idle(40);

        scene.overlay().showOutline(
                PonderPalette.BLUE,
                "nuclear_core",
                util.select().position(corePos),
                40
        );
        scene.overlay().showText(100)
                .attachKeyFrame()
                .pointAt(util.vector().centerOf(corePos))
                .placeNearTarget()
                .text("The Nuclear Core is used to make nuclear powered creations");

        scene.idle(100);

        scene.overlay().showText(100)
                .attachKeyFrame()
                .pointAt(util.vector().centerOf(corePos))
                .placeNearTarget()
                .text("But be careful, it may explode");
        scene.idle(60);
        scene.markAsFinished();
    }
}
