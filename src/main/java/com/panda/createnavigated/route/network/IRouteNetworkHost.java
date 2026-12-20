package com.panda.createnavigated.route.network;

import org.jetbrains.annotations.Nullable;

import java.util.UUID;

/**
 * Implemented by block entities that a Contraption Link can mount onto and bind
 * to a Route Network (e.g., OnboardNavControllerBlockEntity, future RouteDisplay,
 * and future RemoteContraptionController).
 */
public interface IRouteNetworkHost {

    RouteNetworkNodeType getRouteNetworkNodeType();

    default void onRouteNetworkChanged(@Nullable UUID networkId) {
        // Optional hook for hosts that react when bound/unbound
    }
}
