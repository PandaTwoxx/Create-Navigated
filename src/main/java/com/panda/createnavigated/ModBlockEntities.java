package com.panda.createnavigated;

import com.panda.createnavigated.blockentity.CameraSensorBlockEntity;
import com.panda.createnavigated.blockentity.ContraptionLinkBlockEntity;
import com.panda.createnavigated.blockentity.OnboardNavControllerBlockEntity;
import com.tterrag.registrate.util.entry.BlockEntityEntry;

public class ModBlockEntities {
    public static final BlockEntityEntry<OnboardNavControllerBlockEntity> ONBOARD_NAV_CONTROLLER =
            CreateNavigated.REGISTRATE
                    .blockEntity("onboard_nav_controller", OnboardNavControllerBlockEntity::new)
                    .validBlock(ModBlocks.ONBOARD_NAV_CONTROLLER)
                    .register();

    public static final BlockEntityEntry<ContraptionLinkBlockEntity> CONTRAPTION_LINK =
            CreateNavigated.REGISTRATE
                    .blockEntity("contraption_link", ContraptionLinkBlockEntity::new)
                    .validBlock(ModBlocks.CONTRAPTION_LINK)
                    .register();

    public static final BlockEntityEntry<CameraSensorBlockEntity> CAMERA_SENSOR =
            CreateNavigated.REGISTRATE
                    .blockEntity("camera_sensor", CameraSensorBlockEntity::new)
                    .validBlock(ModBlocks.CAMERA_SENSOR)
                    .register();

    public static void register() {}
}
