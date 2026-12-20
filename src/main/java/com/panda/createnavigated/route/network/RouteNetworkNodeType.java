package com.panda.createnavigated.route.network;

import net.minecraft.network.chat.Component;

/**
 * Types of nodes that can belong to a Route Network (Issue #3).
 */
public enum RouteNetworkNodeType {
    ONBOARD_CONTROLLER("onboard_controller"),
    REMOTE_CONTROLLER("remote_controller"),
    ROUTE_DISPLAY("route_display"),
    CONTRAPTION_LINK("contraption_link");

    private final String key;

    RouteNetworkNodeType(String key) {
        this.key = key;
    }

    public String key() {
        return key;
    }

    public Component displayName() {
        return Component.translatable("gui.createnavigated.contraption_link.host." + key);
    }

    public static RouteNetworkNodeType fromKey(String key) {
        for (RouteNetworkNodeType type : values()) {
            if (type.key.equals(key)) {
                return type;
            }
        }
        return CONTRAPTION_LINK;
    }
}
