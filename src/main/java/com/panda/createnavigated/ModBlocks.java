package com.panda.createnavigated;

import com.panda.createnavigated.block.CameraSensorBlock;
import com.panda.createnavigated.block.NuclearCoreBlock;
import com.panda.createnavigated.block.ContraptionLinkBlock;
import com.panda.createnavigated.block.OnboardNavControllerBlock;
import com.panda.createnavigated.item.CameraSensorItem;
import com.panda.createnavigated.item.ContraptionLinkItem;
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
            .properties(p -> p.strength(2.5f, 6.0f).requiresCorrectToolForDrops())
            .blockstate((ctx, prov) -> {})
            .item(CameraSensorItem::new)
            .build()
            .register();

    public static final BlockEntry<NuclearCoreBlock> NUCLEAR_CORE = CreateNavigated.REGISTRATE
            .block("nuclear_core", NuclearCoreBlock::new)
            .initialProperties(() -> Blocks.IRON_BLOCK)
            .properties(p -> p.strength(4.0f, 1201.0f)
                    .requiresCorrectToolForDrops()
                    .lightLevel(s -> s.getValue(NuclearCoreBlock.CRITICAL) ? 15 : 4))
            .blockstate((ctx, prov) -> {})
            .simpleItem()
            .register();

    public static void register() {}
}
