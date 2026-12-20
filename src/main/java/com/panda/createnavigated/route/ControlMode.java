package com.panda.createnavigated.route;

import com.mojang.serialization.Codec;
import net.minecraft.network.chat.Component;
import net.minecraft.util.StringRepresentable;
import org.jetbrains.annotations.NotNull;

/**
 * Output control scheme for Onboard Navigation Controller channels:
 * - STANDARD: Forward, Backward, Steer Left, Steer Right, Up, Down (6 channels)
 * - PLANE: Assumes constant forward flight; outputs Pull Up, Pull Down, Roll Left, Roll Right (channels 0..3)
 */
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
