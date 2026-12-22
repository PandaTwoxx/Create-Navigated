package com.panda.createnavigated.network;

import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

public class ModNetwork {
    public static void register(RegisterPayloadHandlersEvent event) {
        PayloadRegistrar registrar = event.registrar("7");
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
                SaveCameraConfigPayload.TYPE,
                SaveCameraConfigPayload.STREAM_CODEC,
                SaveCameraConfigPayload::handle
        );
        registrar.playToServer(
                SaveLidarConfigPayload.TYPE,
                SaveLidarConfigPayload.STREAM_CODEC,
                SaveLidarConfigPayload::handle
        );
        registrar.playToServer(
                SaveRadarConfigPayload.TYPE,
                SaveRadarConfigPayload.STREAM_CODEC,
                SaveRadarConfigPayload::handle
        );
        registrar.playToServer(
                SaveGimbalConfigPayload.TYPE,
                SaveGimbalConfigPayload.STREAM_CODEC,
                SaveGimbalConfigPayload::handle
        );
        registrar.playToServer(
                RequestNetworkSyncPayload.TYPE,
                RequestNetworkSyncPayload.STREAM_CODEC,
                RequestNetworkSyncPayload::handle
        );
        registrar.playToServer(
                RemoteControllerActionPayload.TYPE,
                RemoteControllerActionPayload.STREAM_CODEC,
                RemoteControllerActionPayload::handle
        );
        registrar.playToClient(
                SyncNetworkControllersPayload.TYPE,
                SyncNetworkControllersPayload.STREAM_CODEC,
                SyncNetworkControllersPayload::handle
        );
    }
}
