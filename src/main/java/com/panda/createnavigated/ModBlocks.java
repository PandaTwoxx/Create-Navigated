package com.panda.createnavigated;

import com.panda.createnavigated.block.CameraSensorBlock;
import com.panda.createnavigated.block.GimbalBlock;
import com.panda.createnavigated.block.LidarSensorBlock;
import com.panda.createnavigated.block.NuclearGeneratorBlock;
import com.panda.createnavigated.block.NuclearCoreBlock;
import com.panda.createnavigated.block.NuclearEngineBlock;
import com.panda.createnavigated.block.RadarSensorBlock;
import com.panda.createnavigated.block.RemoteContraptionControllerBlock;
import com.panda.createnavigated.block.RouteDisplayBlock;
import com.panda.createnavigated.blockentity.NuclearEngineBlockEntity;
import com.simibubi.create.api.stress.BlockStressValues;
import com.panda.createnavigated.block.ContraptionLinkBlock;
import com.panda.createnavigated.block.OnboardNavControllerBlock;
import com.panda.createnavigated.item.CameraSensorItem;
import com.panda.createnavigated.item.ContraptionLinkItem;
import com.panda.createnavigated.item.GimbalItem;
import com.panda.createnavigated.item.LidarSensorItem;
import com.panda.createnavigated.item.RadarSensorItem;
import com.tterrag.registrate.util.entry.BlockEntry;
import net.minecraft.world.level.block.Blocks;

public class ModBlocks {

    public static final BlockEntry<OnboardNavControllerBlock> ONBOARD_NAV_CONTROLLER = CreateNavigated.REGISTRATE
            .block("onboard_nav_controller", OnboardNavControllerBlock::new)
            .initialProperties(() -> Blocks.COPPER_BLOCK)
            .properties(p -> p.strength(3.0f, 6.0f).requiresCorrectToolForDrops().noOcclusion())
            .blockstate((ctx, prov) -> {})
            .simpleItem()
            .register();

    public static final BlockEntry<ContraptionLinkBlock> CONTRAPTION_LINK = CreateNavigated.REGISTRATE
            .block("contraption_link", ContraptionLinkBlock::new)
            .initialProperties(() -> Blocks.COPPER_BLOCK)
            .properties(p -> p.strength(2.5f, 6.0f).requiresCorrectToolForDrops().noOcclusion())
            .blockstate((ctx, prov) -> {})
            .item(ContraptionLinkItem::new)
            .build()
            .register();

    public static final BlockEntry<CameraSensorBlock> CAMERA_SENSOR = CreateNavigated.REGISTRATE
            .block("camera_sensor", CameraSensorBlock::new)
            .initialProperties(() -> Blocks.IRON_BLOCK)
            .properties(p -> p.strength(2.5f, 6.0f).requiresCorrectToolForDrops().noOcclusion())
            .blockstate((ctx, prov) -> {})
            .item(CameraSensorItem::new)
            .build()
            .register();

    public static final BlockEntry<LidarSensorBlock> LIDAR_SENSOR = CreateNavigated.REGISTRATE
            .block("lidar_sensor", LidarSensorBlock::new)
            .initialProperties(() -> Blocks.IRON_BLOCK)
            .properties(p -> p.strength(2.5f, 6.0f).requiresCorrectToolForDrops().noOcclusion())
            .blockstate((ctx, prov) -> {})
            .item(LidarSensorItem::new)
            .build()
            .register();

    public static final BlockEntry<RadarSensorBlock> RADAR_SENSOR = CreateNavigated.REGISTRATE
            .block("radar_sensor", RadarSensorBlock::new)
            .initialProperties(() -> Blocks.IRON_BLOCK)
            .properties(p -> p.strength(2.5f, 6.0f).requiresCorrectToolForDrops().noOcclusion())
            .blockstate((ctx, prov) -> {})
            .item(RadarSensorItem::new)
            .build()
            .register();

    public static final BlockEntry<RouteDisplayBlock> ROUTE_DISPLAY = CreateNavigated.REGISTRATE
            .block("route_display", RouteDisplayBlock::new)
            .initialProperties(() -> Blocks.COPPER_BLOCK)
            .properties(p -> p.strength(3.0f, 6.0f).requiresCorrectToolForDrops())
            .blockstate((ctx, prov) -> {})
            .simpleItem()
            .register();

    public static final BlockEntry<RemoteContraptionControllerBlock> REMOTE_CONTROLLER = CreateNavigated.REGISTRATE
            .block("remote_controller", RemoteContraptionControllerBlock::new)
            .initialProperties(() -> Blocks.COPPER_BLOCK)
            .properties(p -> p.strength(3.0f, 6.0f).requiresCorrectToolForDrops())
            .blockstate((ctx, prov) -> {})
            .simpleItem()
            .register();

    public static final BlockEntry<GimbalBlock> GIMBAL = CreateNavigated.REGISTRATE
            .block("gimbal", GimbalBlock::new)
            .initialProperties(() -> Blocks.IRON_BLOCK)
            .properties(p -> p.strength(3.0f, 6.0f).requiresCorrectToolForDrops().noOcclusion())
            .blockstate((ctx, prov) -> {})
            .item(GimbalItem::new)
            .build()
            .register();

    public static final BlockEntry<NuclearCoreBlock> NUCLEAR_CORE = CreateNavigated.REGISTRATE
            .block("nuclear_core", NuclearCoreBlock::new)
            .initialProperties(() -> Blocks.IRON_BLOCK)
            .properties(p -> p.strength(4.0f, 1200.0f)
                    .requiresCorrectToolForDrops()
                    .noOcclusion()
                    .lightLevel(s -> s.getValue(NuclearCoreBlock.CRITICAL) ? 15 : 4))
            .blockstate((ctx, prov) -> {})
            .simpleItem()
            .register();

    public static final BlockEntry<NuclearEngineBlock> NUCLEAR_ENGINE = CreateNavigated.REGISTRATE
            .block("nuclear_engine", NuclearEngineBlock::new)
            .initialProperties(() -> Blocks.IRON_BLOCK)
            .properties(p -> p.strength(4.0f, 12.0f).requiresCorrectToolForDrops().noOcclusion())
            .onRegister(block -> BlockStressValues.CAPACITIES.register(block, () -> (double) NuclearEngineBlockEntity.STRESS_CAPACITY_PER_RPM))
            .onRegister(BlockStressValues.setGeneratorSpeed((int) NuclearEngineBlockEntity.GENERATED_RPM))
            .blockstate((ctx, prov) -> {})
            .simpleItem()
            .register();

    public static final BlockEntry<NuclearGeneratorBlock> NUCLEAR_GENERATOR = CreateNavigated.REGISTRATE
            .block("nuclear_generator", NuclearGeneratorBlock::new)
            .initialProperties(() -> Blocks.COPPER_BLOCK)
            .properties(p -> p.strength(3.5f, 12.0f).requiresCorrectToolForDrops().noOcclusion())
            .blockstate((ctx, prov) -> {})
            .simpleItem()
            .register();

    public static void register() {}
}
