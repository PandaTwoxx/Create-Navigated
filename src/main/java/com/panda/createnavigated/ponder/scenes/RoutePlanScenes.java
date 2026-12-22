package com.panda.createnavigated.ponder.scenes;

import com.panda.createnavigated.ModItems;
import net.createmod.ponder.api.scene.SceneBuilder;
import net.createmod.ponder.api.scene.SceneBuildingUtil;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.ItemStack;

public class RoutePlanScenes {
    public static void setup(SceneBuilder scene, SceneBuildingUtil util) {
        scene.title("route_plan", "Making a Route Plan");
        scene.configureBasePlate(0, 0, 7);
        scene.showBasePlate();

        BlockPos controllerPos = util.grid().at(2, 1, 3);
        ItemStack routePlanItem = new ItemStack(ModItems.ROUTE_PLAN.get());

        scene.world().showSection(util.select().fromTo(0, 0, 0, 10, 10, 10), Direction.EAST);
        scene.idle(40);

        scene.overlay().showText(60)
                .pointAt(util.vector().centerOf(controllerPos))
                .placeNearTarget()
                .text("Configure your route plan using its menu then place it in the Route slot of the Onboard Navigation Controller.");

        scene.idle(100);
        scene.markAsFinished();;
    }
}
