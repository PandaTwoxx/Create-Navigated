package com.panda.createnavigated.blockentity;

import com.panda.createnavigated.ModMenus;
import com.panda.createnavigated.block.GimbalBlock;
import com.panda.createnavigated.blockentity.OnboardNavControllerBlockEntity.ActiveTarget;
import com.panda.createnavigated.blockentity.OnboardNavControllerBlockEntity.RadarTarget;
import com.panda.createnavigated.menu.GimbalMenu;
import com.panda.createnavigated.route.nav.SablePoseHelper;
import com.panda.createnavigated.route.nav.SablePoseHelper.WorldPose;
import dev.ryanhcode.sable.api.block.BlockEntitySubLevelActor;
import dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3d;

/**
 * Gimbal aiming block for missiles and contraptions.
 * Links to an OnboardNavControllerBlockEntity to resolve its active target
 * (waypoint, dock, or live radar lock) or manual coordinates, computes true
 * world-space aiming angles with optional ballistic elevation lead, emits
 * redstone strength 15 when aligned (analog 0-15 accuracy), and applies
 * damped PD torque when mounted on a Sable sub-level.
 */
public class GimbalBlockEntity extends BlockEntity implements MenuProvider, BlockEntitySubLevelActor {

    public enum AimMode {
        AUTO_CONTROLLER("auto"),
        RADAR_TRACK("radar"),
        MANUAL_COORDS("manual");

        private final String key;

        AimMode(String key) {
            this.key = key;
        }

        public String key() {
            return key;
        }

        public AimMode next() {
            AimMode[] vals = values();
            return vals[(ordinal() + 1) % vals.length];
        }

        public Component displayName() {
            return Component.translatable("gui.createnavigated.gimbal.mode." + key);
        }

        public static AimMode fromKey(String key) {
            for (AimMode m : values()) {
                if (m.key.equals(key)) return m;
            }
            return AUTO_CONTROLLER;
        }
    }

    private static final double MAX_LOCAL_TORQUE = 450.0;

    private @Nullable BlockPos linkedControllerPos;
    private AimMode aimMode = AimMode.AUTO_CONTROLLER;
    private int manualX = 0;
    private int manualY = 64;
    private int manualZ = 0;
    private int toleranceDeg = 3;
    private int torqueGain = 6;
    private boolean ballisticLead = true;
    private boolean applyTorque = true;

    // Live computed aiming telemetry
    private boolean hasTarget = false;
    private String targetLabel = "";
    private @Nullable Vec3 targetWorldPos;
    private double distance = 0.0;
    private double desiredYaw = 0.0;
    private double desiredPitch = 0.0;
    private double currentYaw = 0.0;
    private double currentPitch = 0.0;
    private double angleErrorDeg = 180.0;
    private boolean aligned = false;
    private int alignmentSignal = 0;

    private int syncTicker = 0;

    public GimbalBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    public @Nullable BlockPos getLinkedControllerPos() { return linkedControllerPos; }
    public AimMode getAimMode() { return aimMode; }
    public int getManualX() { return manualX; }
    public int getManualY() { return manualY; }
    public int getManualZ() { return manualZ; }
    public int getToleranceDeg() { return toleranceDeg; }
    public int getTorqueGain() { return torqueGain; }
    public boolean isBallisticLead() { return ballisticLead; }
    public boolean isApplyTorque() { return applyTorque; }

    public boolean hasTarget() { return hasTarget; }
    public String getTargetLabel() { return targetLabel; }
    public @Nullable Vec3 getTargetWorldPos() { return targetWorldPos; }
    public double getDistance() { return distance; }
    public double getDesiredYaw() { return desiredYaw; }
    public double getDesiredPitch() { return desiredPitch; }
    public double getCurrentYaw() { return currentYaw; }
    public double getCurrentPitch() { return currentPitch; }
    public double getAngleErrorDeg() { return angleErrorDeg; }
    public boolean isAligned() { return aligned; }
    public int getAlignmentSignal() { return alignmentSignal; }

    public void setLinkedControllerPos(@Nullable BlockPos pos) {
        this.linkedControllerPos = pos == null ? null : pos.immutable();
        syncToClient();
    }

    public void applyConfig(
            AimMode aimMode,
            int manualX,
            int manualY,
            int manualZ,
            int toleranceDeg,
            int torqueGain,
            boolean ballisticLead,
            boolean applyTorque
    ) {
        this.aimMode = aimMode == null ? AimMode.AUTO_CONTROLLER : aimMode;
        this.manualX = manualX;
        this.manualY = manualY;
        this.manualZ = manualZ;
        this.toleranceDeg = clamp(toleranceDeg, 1, 15);
        this.torqueGain = clamp(torqueGain, 1, 20);
        this.ballisticLead = ballisticLead;
        this.applyTorque = applyTorque;
        syncToClient();
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, GimbalBlockEntity be) {
        if (!(level instanceof ServerLevel serverLevel)) return;
        be.updateAimTelemetry(serverLevel, state);
    }

    private void updateAimTelemetry(ServerLevel serverLevel, BlockState state) {
        WorldPose wp = SablePoseHelper.resolveWorldPose(serverLevel, worldPosition, state, GimbalBlock.FACING);
        Vec3 origin = wp.position();
        Vec3 fwd = wp.forward().lengthSqr() > 1e-6 ? wp.forward().normalize() : new Vec3(0, 0, -1);

        double prevSignal = alignmentSignal;
        boolean prevAligned = aligned;
        boolean prevHasTarget = hasTarget;
        double prevErr = angleErrorDeg;
        String prevLabel = targetLabel;

        currentYaw = compassYawDeg(fwd);
        currentPitch = pitchDeg(fwd);

        ResolvedTarget resolved = resolveTarget(serverLevel);
        if (resolved == null) {
            hasTarget = false;
            targetLabel = "";
            targetWorldPos = null;
            distance = 0.0;
            desiredYaw = currentYaw;
            desiredPitch = currentPitch;
            angleErrorDeg = 180.0;
            aligned = false;
            alignmentSignal = 0;
        } else {
            hasTarget = true;
            targetLabel = resolved.label();
            targetWorldPos = resolved.position();

            Vec3 delta = targetWorldPos.subtract(origin);
            distance = delta.length();
            Vec3 aimDir = computeAimDirection(delta, resolved.ballistic());

            desiredYaw = compassYawDeg(aimDir);
            desiredPitch = pitchDeg(aimDir);

            double dot = clampDouble(fwd.dot(aimDir), -1.0, 1.0);
            angleErrorDeg = Math.toDegrees(Math.acos(dot));
            aligned = angleErrorDeg <= toleranceDeg;
            alignmentSignal = aligned ? 15 : (int) Math.round(15.0 * clampDouble(1.0 - angleErrorDeg / 90.0, 0.0, 1.0));
        }

        if (aligned != prevAligned || alignmentSignal != prevSignal) {
            serverLevel.updateNeighborsAt(worldPosition, getBlockState().getBlock());
        }

        syncTicker++;
        boolean meaningfulChange = hasTarget != prevHasTarget
                || aligned != prevAligned
                || !targetLabel.equals(prevLabel)
                || Math.abs(angleErrorDeg - prevErr) > 1.0;

        if (meaningfulChange || syncTicker >= 10) {
            syncTicker = 0;
            syncToClient();
        }
    }

    @Override
    public void sable$physicsTick(ServerSubLevel subLevel, RigidBodyHandle handle, double timeStep) {
        if (!applyTorque || !hasTarget || targetWorldPos == null || timeStep <= 0.0) return;

        ServerLevel serverLevel = subLevel.getLevel();
        WorldPose wp = SablePoseHelper.resolveWorldPose(serverLevel, worldPosition, getBlockState(), GimbalBlock.FACING);
        Vec3 fwd = wp.forward().lengthSqr() > 1e-6 ? wp.forward().normalize() : new Vec3(0, 0, -1);
        Vec3 delta = targetWorldPos.subtract(wp.position());
        if (delta.lengthSqr() < 1e-4) return;

        boolean useBallistic = ballisticLead && aimMode != AimMode.RADAR_TRACK;
        Vec3 aimDir = computeAimDirection(delta, useBallistic);

        // World-space axis pointing along shortest rotation from current forward -> desired aimDir
        Vec3 cross = fwd.cross(aimDir);
        double sinTheta = cross.length();
        double cosTheta = clampDouble(fwd.dot(aimDir), -1.0, 1.0);
        double angleErr = Math.atan2(sinTheta, cosTheta);
        if (sinTheta < 1e-5 && cosTheta > 0.0) {
            return;
        }
        Vec3 axisWorld = sinTheta >= 1e-5
                ? cross.scale(1.0 / sinTheta)
                : (Math.abs(fwd.y) < 0.9 ? new Vec3(0, 1, 0) : new Vec3(1, 0, 0));

        Vector3d omegaWorld = handle.getAngularVelocity(new Vector3d());
        double kp = torqueGain * 12.0;
        double kd = torqueGain * 4.5;

        Vector3d worldTorque = new Vector3d(
                (axisWorld.x * angleErr * kp - omegaWorld.x * kd) * timeStep,
                (axisWorld.y * angleErr * kp - omegaWorld.y * kd) * timeStep,
                (axisWorld.z * angleErr * kp - omegaWorld.z * kd) * timeStep
        );

        double mag = worldTorque.length();
        double maxStepTorque = MAX_LOCAL_TORQUE * timeStep;
        if (mag > maxStepTorque && mag > 1e-6) {
            worldTorque.mul(maxStepTorque / mag);
        }

        Vector3d localTorque = subLevel.logicalPose().transformNormalInverse(worldTorque, new Vector3d());
        handle.applyTorqueImpulse(localTorque);
    }

    private record ResolvedTarget(Vec3 position, String label, boolean ballistic) {}

    private @Nullable ResolvedTarget resolveTarget(ServerLevel level) {
        if (aimMode == AimMode.MANUAL_COORDS) {
            return new ResolvedTarget(
                    Vec3.atCenterOf(new BlockPos(manualX, manualY, manualZ)),
                    "Manual",
                    ballisticLead
            );
        }

        if (linkedControllerPos == null || !level.isLoaded(linkedControllerPos)) {
            return null;
        }
        BlockEntity raw = level.getBlockEntity(linkedControllerPos);
        if (!(raw instanceof OnboardNavControllerBlockEntity controller)) {
            return null;
        }

        if (aimMode == AimMode.RADAR_TRACK) {
            RadarTarget radar = controller.getActiveRadarTarget(level);
            if (radar == null) return null;
            return new ResolvedTarget(radar.position(), "Radar: " + radar.targetName(), false);
        }

        ActiveTarget target = controller.getActiveAimTarget(level);
        if (target == null) return null;
        return new ResolvedTarget(target.position(), target.label(), ballisticLead || target.ballistic());
    }

    private Vec3 computeAimDirection(Vec3 delta, boolean useBallistic) {
        double dist = delta.length();
        if (dist < 1e-4) {
            return new Vec3(0, 0, -1);
        }
        if (!useBallistic || !ballisticLead) {
            return delta.scale(1.0 / dist);
        }
        double horizDist = Math.hypot(delta.x, delta.z);
        if (horizDist < 1.0) {
            return delta.scale(1.0 / dist);
        }
        // Lightweight parabolic lead elevation clamped up to +45 deg above line of sight
        double basePitch = Math.atan2(delta.y, horizDist);
        double leadRad = Math.min(Math.toRadians(35.0), Math.toRadians(horizDist * 0.22));
        double finalPitch = clampDouble(basePitch + leadRad, Math.toRadians(-85.0), Math.toRadians(85.0));
        double cosP = Math.cos(finalPitch);
        return new Vec3(
                (delta.x / horizDist) * cosP,
                Math.sin(finalPitch),
                (delta.z / horizDist) * cosP
        ).normalize();
    }

    private static double compassYawDeg(Vec3 dir) {
        // Compass bearing: 0° = North (-Z), 90° = East (+X), 180° = South (+Z), 270° = West (-X)
        double deg = Math.toDegrees(Math.atan2(dir.x, -dir.z));
        return deg < 0.0 ? deg + 360.0 : deg;
    }

    private static double pitchDeg(Vec3 dir) {
        double horiz = Math.hypot(dir.x, dir.z);
        return Math.toDegrees(Math.atan2(dir.y, horiz));
    }

    private void syncToClient() {
        setChanged();
        if (level != null && !level.isClientSide) {
            BlockState state = getBlockState();
            level.sendBlockUpdated(worldPosition, state, state, Block.UPDATE_ALL);
        }
    }

    private static int clamp(int val, int min, int max) {
        return Math.max(min, Math.min(max, val));
    }

    private static double clampDouble(double val, double min, double max) {
        return Math.max(min, Math.min(max, val));
    }

    @Override
    protected void saveAdditional(@NotNull CompoundTag tag, HolderLookup.@NotNull Provider registries) {
        super.saveAdditional(tag, registries);
        if (linkedControllerPos != null) {
            tag.putLong("LinkedController", linkedControllerPos.asLong());
        }
        tag.putString("AimMode", aimMode.key());
        tag.putInt("ManualX", manualX);
        tag.putInt("ManualY", manualY);
        tag.putInt("ManualZ", manualZ);
        tag.putInt("ToleranceDeg", toleranceDeg);
        tag.putInt("TorqueGain", torqueGain);
        tag.putBoolean("BallisticLead", ballisticLead);
        tag.putBoolean("ApplyTorque", applyTorque);
        tag.putBoolean("HasTarget", hasTarget);
        if (!targetLabel.isEmpty()) tag.putString("TargetLabel", targetLabel);
        if (targetWorldPos != null) {
            tag.putDouble("TargetX", targetWorldPos.x);
            tag.putDouble("TargetY", targetWorldPos.y);
            tag.putDouble("TargetZ", targetWorldPos.z);
        }
        tag.putDouble("Distance", distance);
        tag.putDouble("DesiredYaw", desiredYaw);
        tag.putDouble("DesiredPitch", desiredPitch);
        tag.putDouble("CurrentYaw", currentYaw);
        tag.putDouble("CurrentPitch", currentPitch);
        tag.putDouble("AngleError", angleErrorDeg);
        tag.putBoolean("Aligned", aligned);
        tag.putInt("AlignmentSignal", alignmentSignal);
    }

    @Override
    protected void loadAdditional(@NotNull CompoundTag tag, HolderLookup.@NotNull Provider registries) {
        super.loadAdditional(tag, registries);
        linkedControllerPos = tag.contains("LinkedController") ? BlockPos.of(tag.getLong("LinkedController")) : null;
        aimMode = AimMode.fromKey(tag.getString("AimMode"));
        manualX = tag.getInt("ManualX");
        manualY = tag.contains("ManualY") ? tag.getInt("ManualY") : 64;
        manualZ = tag.getInt("ManualZ");
        toleranceDeg = tag.contains("ToleranceDeg") ? clamp(tag.getInt("ToleranceDeg"), 1, 15) : 3;
        torqueGain = tag.contains("TorqueGain") ? clamp(tag.getInt("TorqueGain"), 1, 20) : 6;
        ballisticLead = !tag.contains("BallisticLead") || tag.getBoolean("BallisticLead");
        applyTorque = !tag.contains("ApplyTorque") || tag.getBoolean("ApplyTorque");
        hasTarget = tag.getBoolean("HasTarget");
        targetLabel = tag.getString("TargetLabel");
        if (tag.contains("TargetX") && tag.contains("TargetY") && tag.contains("TargetZ")) {
            targetWorldPos = new Vec3(tag.getDouble("TargetX"), tag.getDouble("TargetY"), tag.getDouble("TargetZ"));
        } else {
            targetWorldPos = null;
        }
        distance = tag.getDouble("Distance");
        desiredYaw = tag.getDouble("DesiredYaw");
        desiredPitch = tag.getDouble("DesiredPitch");
        currentYaw = tag.getDouble("CurrentYaw");
        currentPitch = tag.getDouble("CurrentPitch");
        angleErrorDeg = tag.contains("AngleError") ? tag.getDouble("AngleError") : 180.0;
        aligned = tag.getBoolean("Aligned");
        alignmentSignal = tag.getInt("AlignmentSignal");
    }

    @Override
    public @NotNull CompoundTag getUpdateTag(HolderLookup.@NotNull Provider registries) {
        return saveWithoutMetadata(registries);
    }

    @Override
    public @Nullable Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    @Override
    public @NotNull Component getDisplayName() {
        return Component.translatable("block.createnavigated.gimbal");
    }

    @Override
    public @Nullable AbstractContainerMenu createMenu(int id, @NotNull Inventory inv, @NotNull Player player) {
        return new GimbalMenu(ModMenus.GIMBAL.get(), id, inv, this);
    }
}
