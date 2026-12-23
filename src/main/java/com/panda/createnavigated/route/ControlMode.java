package com.panda.createnavigated.route;

import com.mojang.serialization.Codec;
import net.minecraft.network.chat.Component;
import net.minecraft.util.StringRepresentable;
import org.jetbrains.annotations.NotNull;

public enum ControlMode implements StringRepresentable {
    STANDARD("standard"),
    PLANE("plane");

    public static final Codec<ControlMode> CODEC = StringRepresentable.fromEnum(ControlMode::values);

    private final String serializedName;

    ControlMode(String serializedName) {
        this.serializedName = serializedName;
    }

    @Override
    public @NotNull String getSerializedName() {
        return serializedName;
    }

    public Component displayName() {
        return Component.translatable("gui.createnavigated.route_plan.control." + serializedName);
    }

    public ControlMode toggle() {
        return this == STANDARD ? PLANE : STANDARD;
    }

    public static ControlMode fromKey(String key) {
        return "plane".equals(key) ? PLANE : STANDARD;
    }
}
