package com.panda.createnavigated.route;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.util.StringRepresentable;
import org.jetbrains.annotations.NotNull;

/**
 * Pure data representation of a single step in a Route Plan instruction list.
 */
public record RouteInstruction(
        InstructionType type,
        String label,
        int x,
        int y,
        int z,
        int value,
        int extraValue
) {

    public enum InstructionType implements StringRepresentable {
        GO_TO_WAYPOINT("go_to_waypoint"),
        WAIT_REDSTONE("wait_redstone"),
        LOOP("loop"),
        MAP_ROAD("map_road"),
        RETURN_TO_DOCK("return_to_dock"),
        WAIT_TIME("wait_time"),
        WAIT_BATTERY_FULL("wait_battery_full"),
        UNDOCK("undock"),
        PULSE_REDSTONE_LINK("pulse_redstone_link"),
        FOLLOW_RADAR("follow_radar");

        public static final Codec<InstructionType> CODEC = StringRepresentable.fromEnum(InstructionType::values);

        private final String serializedName;

        InstructionType(String serializedName) {
            this.serializedName = serializedName;
        }

        @Override
        public @NotNull String getSerializedName() {
            return serializedName;
        }

        public Component displayName() {
            return Component.translatable("gui.createnavigated.route_plan.inst." + serializedName);
        }

        public InstructionType next() {
            InstructionType[] vals = values();
            return vals[(ordinal() + 1) % vals.length];
        }

        public static InstructionType fromKey(String key) {
            for (InstructionType type : values()) {
                if (type.serializedName.equals(key)) {
                    return type;
                }
            }
            return GO_TO_WAYPOINT;
        }
    }

    public static final Codec<RouteInstruction> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            InstructionType.CODEC.fieldOf("type").forGetter(RouteInstruction::type),
            Codec.STRING.optionalFieldOf("label", "").forGetter(RouteInstruction::label),
            Codec.INT.optionalFieldOf("x", 0).forGetter(RouteInstruction::x),
            Codec.INT.optionalFieldOf("y", 0).forGetter(RouteInstruction::y),
            Codec.INT.optionalFieldOf("z", 0).forGetter(RouteInstruction::z),
            Codec.INT.optionalFieldOf("value", 0).forGetter(RouteInstruction::value),
            Codec.INT.optionalFieldOf("extra_value", 0).forGetter(RouteInstruction::extraValue)
    ).apply(instance, RouteInstruction::new));

    public static final StreamCodec<RegistryFriendlyByteBuf, RouteInstruction> STREAM_CODEC = StreamCodec.of(
            (buf, inst) -> {
                buf.writeUtf(inst.type().getSerializedName(), 32);
                buf.writeUtf(inst.label(), 64);
                buf.writeInt(inst.x());
                buf.writeInt(inst.y());
                buf.writeInt(inst.z());
                buf.writeInt(inst.value());
                buf.writeInt(inst.extraValue());
            },
            buf -> new RouteInstruction(
                    InstructionType.fromKey(buf.readUtf(32)),
                    buf.readUtf(64),
                    buf.readInt(),
                    buf.readInt(),
                    buf.readInt(),
                    buf.readInt(),
                    buf.readInt()
            )
    );

    public RouteInstruction {
        type = type == null ? InstructionType.GO_TO_WAYPOINT : type;
        label = label == null ? "" : label.trim();

        switch (type) {
            case WAIT_REDSTONE -> value = Math.max(1, Math.min(15, value == 0 ? 1 : value));
            case LOOP -> value = Math.max(0, Math.min(9999, value)); // 0 = infinite
            case WAIT_TIME -> value = Math.max(0, Math.min(86400, value));
            case PULSE_REDSTONE_LINK -> {
                value = Math.max(1, Math.min(15, value == 0 ? 15 : value));
                extraValue = Math.max(1, Math.min(1200, extraValue == 0 ? 20 : extraValue));
            }
            case FOLLOW_RADAR -> {
                value = Math.max(0, Math.min(64, value));       // standoff distance (blocks)
                extraValue = Math.max(0, Math.min(3600, extraValue)); // timeout (seconds, 0 = infinite)
            }
            default -> {
                // No extra clamping needed for waypoint coords or parameterless instructions
            }
        }
    }

    public BlockPos pos() {
        return new BlockPos(x, y, z);
    }

    public String summary() {
        return switch (type) {
            case GO_TO_WAYPOINT -> {
                String name = label.isBlank() ? "Waypoint" : label;
                yield name + " (" + x + ", " + y + ", " + z + ")";
            }
            case WAIT_REDSTONE -> "Wait RS >= " + value;
            case LOOP -> value == 0 ? "Loop (infinite)" : "Loop x" + value;
            case MAP_ROAD -> "Map Road";
            case RETURN_TO_DOCK -> "Return to Dock";
            case WAIT_TIME -> "Wait " + value + "s";
            case WAIT_BATTERY_FULL -> "Wait Battery Full";
            case UNDOCK -> "Undock";
            case PULSE_REDSTONE_LINK -> "Pulse Link str " + value + " (" + extraValue + "t)";
            case FOLLOW_RADAR -> extraValue == 0
                    ? "Follow Radar (dist " + value + "m)"
                    : "Follow Radar (dist " + value + "m, " + extraValue + "s)";
        };
    }

    public Component detailTooltip() {
        if (type == InstructionType.MAP_ROAD) {
            return Component.translatable("gui.createnavigated.route_plan.inst.map_road.tooltip");
        }
        if (type == InstructionType.FOLLOW_RADAR) {
            return Component.translatable("gui.createnavigated.route_plan.inst.follow_radar.tooltip");
        }
        return Component.literal(summary());
    }
}
