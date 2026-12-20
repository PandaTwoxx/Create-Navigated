package com.panda.createnavigated.network;

import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

public class ModNetwork {
    public static void register(RegisterPayloadHandlersEvent event) {
        PayloadRegistrar registrar = event.registrar("1");
        registrar.playToServer(
                SetGhostLinkPayload.TYPE,
                SetGhostLinkPayload.STREAM_CODEC,
                SetGhostLinkPayload::handle
        );
    }
}
