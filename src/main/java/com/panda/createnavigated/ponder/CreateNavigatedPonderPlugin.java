package com.panda.createnavigated.ponder;

import com.panda.createnavigated.CreateNavigated;
import com.panda.createnavigated.ModPonderTags;
import com.panda.createnavigated.ModPonders;
import net.createmod.ponder.api.registration.PonderPlugin;
import net.createmod.ponder.api.registration.PonderSceneRegistrationHelper;
import net.createmod.ponder.api.registration.PonderTagRegistrationHelper;
import net.minecraft.resources.ResourceLocation;

public class CreateNavigatedPonderPlugin implements PonderPlugin {

    @Override
    public String getModId() {
        return CreateNavigated.MODID;
    }

    @Override
    public void registerScenes(PonderSceneRegistrationHelper<ResourceLocation> helper) {
        ModPonders.register(helper);
    }

    @Override
    public void registerTags(PonderTagRegistrationHelper<ResourceLocation> helper) {
        ModPonderTags.register(helper);
    }
}