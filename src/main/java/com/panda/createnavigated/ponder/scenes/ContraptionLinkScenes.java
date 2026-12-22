package com.panda.createnavigated.ponder.scenes;

import com.panda.createnavigated.ModBlocks;
import net.createmod.catnip.math.Pointing;
import net.createmod.ponder.api.PonderPalette;
import net.createmod.ponder.api.scene.SceneBuilder;
import net.createmod.ponder.api.scene.SceneBuildingUtil;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.ItemStack;

public class ContraptionLinkScenes{
    public static void setup(SceneBuilder scene, SceneBuildingUtil util) {
        scene.title("contraption_link", "Linking Navigated Components to a Contraption Network");
        scene.configureBasePlate(0, 0, 7);
        scene.showBasePlate();

        BlockPos linkAPos = util.grid().at(3, 1, 2);
        BlockPos linkBPos = util.grid().at(2, 2, 4);
        BlockPos linkCPos = util.grid().at(2, 2, 5);

        ItemStack linkItem = new ItemStack(ModBlocks.CONTRAPTION_LINK.get());

        scene.world().showSection(util.select().fromTo(0, 1, 0, 7, 1, 5), Direction.DOWN);
        scene.overlay().showOutline(
                PonderPalette.BLUE,
                "linka",
                util.select().position(linkAPos),
                40
        );
        scene.overlay().showControls(
                util.vector().topOf(linkAPos),
                Pointing.DOWN,
                100
        ).rightClick();
        scene.overlay().showText(100)
                .text("Place a contraption link to start a new contraption network")
                .attachKeyFrame()
                .placeNearTarget()
                .pointAt(util.vector().centerOf(linkAPos));
        scene.idle(100);

        scene.overlay().showControls(
                util.vector().topOf(linkAPos),
                Pointing.DOWN,
                100
        ).rightClick().whileSneaking().withItem(linkItem);
        scene.overlay().showText(100)
                .text("Shift-Right Click a contraption link to bind it to an existing network")
                .attachKeyFrame()
                .placeNearTarget()
                .pointAt(util.vector().centerOf(linkAPos));

        scene.idle(60);
        scene.world().showSection(util.select().position(linkBPos), Direction.EAST);
        scene.world().showSection(util.select().position(linkCPos), Direction.EAST);
        scene.markAsFinished();
    }
}
