package com.panda.createnavigated.route;

import com.mojang.serialization.Codec;
import net.minecraft.network.chat.Component;
import net.minecraft.util.StringRepresentable;
import org.jetbrains.annotations.NotNull;

public enum RouteMode implements StringRepresentable {
    MODE_2D("2d"),
    MODE_3D("3d");

    public static final Codec<RouteMode> CODEC = StringRepresentable.fromEnum(RouteMode::values);

    private final String serializedName;

    RouteMode(String serializedName) {
        this.serializedName = serializedName;
    }

    @Override
    public @NotNull String getSerializedName() {
        return serializedName;
    }

    public Component displayName() {
        return Component.translatable("gui.createnavigated.route_plan.mode." + serializedName);
    }

    public static RouteMode fromKey(String key) {
        return "3d".equals(key) ? MODE_3D : MODE_2D;
    }
}
