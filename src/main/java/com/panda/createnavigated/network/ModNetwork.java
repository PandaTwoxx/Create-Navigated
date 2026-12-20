package com.panda.createnavigated.network;

import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

public class ModNetwork {
    public static void register(RegisterPayloadHandlersEvent event) {
        PayloadRegistrar registrar = event.registrar("4");
        registrar.playToServer(
                SetGhostLinkPayload.TYPE,
                SetGhostLinkPayload.STREAM_CODEC,
                SetGhostLinkPayload::handle
        );
        registrar.playToServer(
                SaveRoutePlanPayload.TYPE,
                SaveRoutePlanPayload.STREAM_CODEC,
                SaveRoutePlanPayload::handle
        );
        registrar.playToServer(
                SaveContraptionLinkPayload.TYPE,
                SaveContraptionLinkPayload.STREAM_CODEC,
                SaveContraptionLinkPayload::handle
        );
        registrar.playToServer(
                SaveCameraConfigPayload.TYPE,
                SaveCameraConfigPayload.STREAM_CODEC,
                SaveCameraConfigPayload::handle
        );
    }
}
