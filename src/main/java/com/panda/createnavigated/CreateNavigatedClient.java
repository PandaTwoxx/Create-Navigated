package com.panda.createnavigated;

import com.panda.createnavigated.ponder.CreateNavigatedPonderPlugin;
import net.createmod.ponder.foundation.PonderIndex;
import net.minecraft.client.Minecraft;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import net.neoforged.neoforge.client.gui.ConfigurationScreen;
import net.neoforged.neoforge.client.gui.IConfigScreenFactory;

@Mod(value = CreateNavigated.MODID, dist = Dist.CLIENT)
@EventBusSubscriber(modid = CreateNavigated.MODID, value = Dist.CLIENT)
public class CreateNavigatedClient {
    public CreateNavigatedClient(ModContainer container) {
        container.registerExtensionPoint(IConfigScreenFactory.class, ConfigurationScreen::new);
    }

    @SubscribeEvent
    static void onClientSetup(FMLClientSetupEvent event) {
        event.enqueueWork(() -> {
            PonderIndex.addPlugin(new CreateNavigatedPonderPlugin());
        });

        CreateNavigated.LOGGER.info("HELLO FROM CLIENT SETUP");
        CreateNavigated.LOGGER.info("MINECRAFT NAME >> {}", Minecraft.getInstance().getUser().getName());
    }
}