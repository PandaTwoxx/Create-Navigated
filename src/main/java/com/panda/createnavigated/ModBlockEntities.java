package com.panda.createnavigated;

import com.panda.createnavigated.blockentity.CameraSensorBlockEntity;
import com.panda.createnavigated.blockentity.GimbalBlockEntity;
import com.panda.createnavigated.blockentity.LidarSensorBlockEntity;
import com.panda.createnavigated.blockentity.NuclearGeneratorBlockEntity;
import com.panda.createnavigated.blockentity.NuclearCoreBlockEntity;
import com.panda.createnavigated.blockentity.NuclearEngineBlockEntity;
import com.panda.createnavigated.blockentity.ContraptionLinkBlockEntity;
import com.panda.createnavigated.blockentity.OnboardNavControllerBlockEntity;
import com.panda.createnavigated.blockentity.RadarSensorBlockEntity;
import com.panda.createnavigated.blockentity.RemoteContraptionControllerBlockEntity;
import com.panda.createnavigated.blockentity.RouteDisplayBlockEntity;
import com.simibubi.create.AllPartialModels;
import com.simibubi.create.content.kinetics.base.DirectionalKineticBlock;
import com.simibubi.create.content.kinetics.base.OrientedRotatingVisual;
import dev.engine_room.flywheel.lib.model.Models;
import net.minecraft.core.Direction;
import com.simibubi.create.content.kinetics.base.ShaftRenderer;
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

    public static final BlockEntityEntry<LidarSensorBlockEntity> LIDAR_SENSOR =
            CreateNavigated.REGISTRATE
                    .blockEntity("lidar_sensor", LidarSensorBlockEntity::new)
                    .validBlock(ModBlocks.LIDAR_SENSOR)
                    .register();

    public static final BlockEntityEntry<RadarSensorBlockEntity> RADAR_SENSOR =
            CreateNavigated.REGISTRATE
                    .blockEntity("radar_sensor", RadarSensorBlockEntity::new)
                    .validBlock(ModBlocks.RADAR_SENSOR)
                    .register();

    public static final BlockEntityEntry<RouteDisplayBlockEntity> ROUTE_DISPLAY =
            CreateNavigated.REGISTRATE
                    .blockEntity("route_display", RouteDisplayBlockEntity::new)
                    .validBlock(ModBlocks.ROUTE_DISPLAY)
                    .register();

    public static final BlockEntityEntry<RemoteContraptionControllerBlockEntity> REMOTE_CONTROLLER =
            CreateNavigated.REGISTRATE
                    .blockEntity("remote_controller", RemoteContraptionControllerBlockEntity::new)
                    .validBlock(ModBlocks.REMOTE_CONTROLLER)
                    .register();

    public static final BlockEntityEntry<GimbalBlockEntity> GIMBAL =
            CreateNavigated.REGISTRATE
                    .blockEntity("gimbal", GimbalBlockEntity::new)
                    .validBlock(ModBlocks.GIMBAL)
                    .register();

    public static final BlockEntityEntry<NuclearCoreBlockEntity> NUCLEAR_CORE =
            CreateNavigated.REGISTRATE
                    .blockEntity("nuclear_core", NuclearCoreBlockEntity::new)
                    .validBlock(ModBlocks.NUCLEAR_CORE)
                    .register();

    public static final BlockEntityEntry<NuclearEngineBlockEntity> NUCLEAR_ENGINE =
            CreateNavigated.REGISTRATE
                    .blockEntity("nuclear_engine", NuclearEngineBlockEntity::new)
                    .visual(() -> (context, be, partialTick) -> new OrientedRotatingVisual<>(
                            context,
                            be,
                            partialTick,
                            Direction.SOUTH,
                            be.getBlockState().getValue(DirectionalKineticBlock.FACING).getOpposite(),
                            Models.partial(AllPartialModels.SHAFT_HALF)
                    ), false)
                    .validBlock(ModBlocks.NUCLEAR_ENGINE)
                    .renderer(() -> ShaftRenderer::new)
                    .register();

    public static final BlockEntityEntry<NuclearGeneratorBlockEntity> NUCLEAR_GENERATOR =
            CreateNavigated.REGISTRATE
                    .blockEntity("nuclear_generator", NuclearGeneratorBlockEntity::new)
                    .validBlock(ModBlocks.NUCLEAR_GENERATOR)
                    .register();

    public static void register() {}
}
