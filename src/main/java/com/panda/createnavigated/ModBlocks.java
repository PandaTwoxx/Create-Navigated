package com.panda.createnavigated;

import com.panda.createnavigated.block.ContraptionLinkBlock;
import com.panda.createnavigated.item.ContraptionLinkItem;
import com.panda.createnavigated.block.OnboardNavControllerBlock;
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

    public static void register() {
        // Triggers static field registration when called from CreateNavigated
    }
}
