package com.panda.createnavigated.route.network;

import org.jetbrains.annotations.Nullable;

import java.util.UUID;

public interface IRouteNetworkHost {

    RouteNetworkNodeType getRouteNetworkNodeType();

    default void onRouteNetworkChanged(@Nullable UUID networkId) {

    }
}
