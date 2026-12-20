package com.panda.createnavigated.route.nav;

import com.panda.createnavigated.block.OnboardNavControllerBlock;
import com.panda.createnavigated.blockentity.OnboardNavControllerBlockEntity;
import com.panda.createnavigated.item.RoutePlanItem;
import com.panda.createnavigated.route.ControlMode;
import com.panda.createnavigated.route.RouteConfig;
import com.panda.createnavigated.route.RouteInstruction;
import com.panda.createnavigated.route.RouteMode;
import com.panda.createnavigated.route.RoutePlanData;
import com.panda.createnavigated.route.nav.SablePoseHelper.WorldPose;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Server-ticked instruction executor for OnboardNavControllerBlockEntity.
 * Supports STANDARD 6-channel mode and PLANE 4-channel flight mode, 2D road-following A*,
 * Standard 3D cruising, and Ballistic 3D parabolic arcs.
 */
public class NavControllerRunner {

    private static final double ARRIVAL_RADIUS_SQR = 4.0;
    private static final int MAP_ROAD_START_GRACE_STEPS = 4;

    private int instructionIndex = 0;
    private int waitTicksRemaining = 0;
    private int loopCounter = 0;
    private int pulseTicksRemaining = 0;
    private int pulseStrength = 0;
    private boolean pathComputed = false;
    private final Deque<BlockPos> activePath = new ArrayDeque<>();

    // MAP_ROAD state
    private BlockPos mapRoadStartPos = null;
    private int mapRoadTicks = 0;
    private final Set<BlockPos> visitedRoadTiles = new HashSet<>();

    public void reset() {
        instructionIndex = 0;
        waitTicksRemaining = 0;
        loopCounter = 0;
        pulseTicksRemaining = 0;
        pulseStrength = 0;
        pathComputed = false;
        activePath.clear();
        mapRoadStartPos = null;
        mapRoadTicks = 0;
        visitedRoadTiles.clear();
    }

    public int getInstructionIndex() {
        return instructionIndex;
    }

    public void tick(ServerLevel level, OnboardNavControllerBlockEntity controller) {
        ItemStack planStack = controller.inventory.getStackInSlot(1);
        if (!(planStack.getItem() instanceof RoutePlanItem)) {
            controller.stopRoute();
            return;
        }

        RoutePlanData plan = RoutePlanItem.getData(planStack);
        List<RouteInstruction> instructions = plan.instructions();
        if (instructions.isEmpty() || instructionIndex >= instructions.size()) {
            controller.stopRoute();
            return;
        }

        RouteConfig config = plan.config();
        RouteInstruction inst = instructions.get(instructionIndex);
        int[] rawOutputs = new int[OnboardNavControllerBlockEntity.CHANNEL_COUNT];

        switch (inst.type()) {
            case GO_TO_WAYPOINT -> handleTravel(level, controller, config, inst.pos(), rawOutputs);
            case RETURN_TO_DOCK -> {
                if (config.hasDock()) {
                    handleTravel(level, controller, config, config.dockPos(), rawOutputs);
                } else {
                    advanceInstruction();
                }
            }
            case WAIT_TIME -> {
                if (waitTicksRemaining <= 0) {
                    waitTicksRemaining = Math.max(1, inst.value()) * 20;
                }
                waitTicksRemaining--;
                if (waitTicksRemaining <= 0) {
                    advanceInstruction();
                }
            }
            case WAIT_REDSTONE -> {
                int signal = level.getBestNeighborSignal(controller.getBlockPos());
                if (signal >= Math.max(1, inst.value())) {
                    advanceInstruction();
                }
            }
            case WAIT_BATTERY_FULL -> {
                if (level.hasNeighborSignal(controller.getBlockPos())) {
                    advanceInstruction();
                }
            }
            case UNDOCK -> {
                if (waitTicksRemaining <= 0) {
                    waitTicksRemaining = 10;
                }
                waitTicksRemaining--;
                if (waitTicksRemaining <= 0) {
                    advanceInstruction();
                }
            }
            case PULSE_REDSTONE_LINK -> {
                if (pulseTicksRemaining <= 0) {
                    pulseTicksRemaining = Math.max(1, inst.extraValue());
                    pulseStrength = Math.max(1, Math.min(15, inst.value()));
                }
                rawOutputs[0] = pulseStrength;
                pulseTicksRemaining--;
                if (pulseTicksRemaining <= 0) {
                    advanceInstruction();
                }
            }
            case LOOP -> {
                int limit = inst.value(); // 0 = infinite
                if (limit == 0 || loopCounter < limit) {
                    loopCounter++;
                    instructionIndex = 0;
                    pathComputed = false;
                    activePath.clear();
                } else {
                    loopCounter = 0;
                    advanceInstruction();
                }
            }
            case MAP_ROAD -> handleMapRoad(level, controller, config, rawOutputs);
        }

        // Apply config maxRedstoneLevels clamping and transmit to ALL link pairs on each channel
        for (int ch = 0; ch < OnboardNavControllerBlockEntity.CHANNEL_COUNT; ch++) {
            int maxAllowed = config.getMaxRedstoneLevel(ch);
            int clamped = Math.max(0, Math.min(maxAllowed, rawOutputs[ch]));
            controller.updateChannelPower(ch, clamped);
        }
    }

    private void handleTravel(ServerLevel level, OnboardNavControllerBlockEntity controller, RouteConfig config, BlockPos goal, int[] out) {
        WorldPose wp = SablePoseHelper.resolveWorldPose(
                level, controller.getBlockPos(), controller.getBlockState(), OnboardNavControllerBlock.FACING
        );
        BlockPos current = BlockPos.containing(wp.position());

        if (!pathComputed) {
            activePath.clear();
            if (config.mode() == RouteMode.MODE_2D) {
                List<BlockPos> path = RoutePathfinder.find2DPath(
                        current, goal, config,
                        pos -> controller.lookupKnownMapEntry(level, pos)
                );
                activePath.addAll(path);
            } else if (config.ballisticTrajectory()) {
                activePath.addAll(BallisticArc.sample(current, goal, config.cruisingAltitude(), 12));
            } else {
                BlockPos ascend = new BlockPos(current.getX(), config.cruisingAltitude(), current.getZ());
                BlockPos cruise = new BlockPos(goal.getX(), config.cruisingAltitude(), goal.getZ());
                activePath.add(ascend);
                activePath.add(cruise);
                activePath.add(goal.immutable());
            }
            pathComputed = true;
        }

        double finalRadius = config.arrivalRadius();
        double stepRadius = Math.min(finalRadius, 3.0);

        while (!activePath.isEmpty()) {
            boolean isFinalNode = activePath.size() == 1;
            double radius = isFinalNode ? finalRadius : stepRadius;
            double radiusSqr = radius * radius;
            Vec3 nodeCenter = Vec3.atCenterOf(activePath.peekFirst());

            double distSqr;
            if (isFinalNode && config.mode() == RouteMode.MODE_2D) {
                double dx = wp.position().x - nodeCenter.x;
                double dz = wp.position().z - nodeCenter.z;
                distSqr = dx * dx + dz * dz;
            } else {
                distSqr = wp.position().distanceToSqr(nodeCenter);
            }

            if (distSqr <= radiusSqr) {
                activePath.pollFirst();
            } else {
                break;
            }
        }

        if (activePath.isEmpty()) {
            advanceInstruction();
            return;
        }

        BlockPos target = activePath.peekFirst();
        steerToward(wp, Vec3.atCenterOf(target), config.controlMode(), out);
    }

    private void handleMapRoad(ServerLevel level, OnboardNavControllerBlockEntity controller, RouteConfig config, int[] out) {
        WorldPose wp = SablePoseHelper.resolveWorldPose(
                level, controller.getBlockPos(), controller.getBlockState(), OnboardNavControllerBlock.FACING
        );
        BlockPos pos = BlockPos.containing(wp.position());
        if (mapRoadStartPos == null) {
            mapRoadStartPos = pos.immutable();
            mapRoadTicks = 0;
            visitedRoadTiles.clear();
        }
        mapRoadTicks++;

        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                BlockPos floorPos = pos.offset(dx, -1, dz);
                BlockState bs = level.getBlockState(floorPos);
                if (!bs.isAir()) {
                    ResourceLocation id = BuiltInRegistries.BLOCK.getKey(bs.getBlock());
                    boolean solid = !bs.getCollisionShape(level, floorPos).isEmpty();
                    if (config.roadBlocks().isEmpty() || config.isRoadBlock(id)) {
                        controller.recordSeenBlock(level, floorPos, id, solid);
                        visitedRoadTiles.add(floorPos.immutable());
                    }
                }
            }
        }

        if (config.controlMode() == ControlMode.STANDARD) {
            out[0] = 8;
        }

        boolean closedLoop = visitedRoadTiles.size() >= MAP_ROAD_START_GRACE_STEPS
                && mapRoadTicks > 40
                && pos.distManhattan(mapRoadStartPos) <= 2;
        boolean diskFull = controller.isStorageDiskFull();

        if (closedLoop || diskFull || mapRoadTicks > 2400) {
            mapRoadStartPos = null;
            mapRoadTicks = 0;
            visitedRoadTiles.clear();
            advanceInstruction();
        }
    }

    private void steerToward(WorldPose wp, Vec3 target, ControlMode controlMode, int[] out) {
        Vec3 toTarget = target.subtract(wp.position());
        double forwardDot = toTarget.dot(wp.forward());
        double rightDot = toTarget.dot(wp.right());
        double upDot = toTarget.dot(wp.up());

        if (controlMode == ControlMode.PLANE) {
            if (upDot > 1.0) {
                out[0] = strengthFromDelta(upDot, 16.0);
            } else if (upDot < -1.0) {
                out[1] = strengthFromDelta(-upDot, 16.0);
            }
            if (rightDot < -1.0) {
                out[2] = strengthFromDelta(-rightDot, 16.0);
            } else if (rightDot > 1.0) {
                out[3] = strengthFromDelta(rightDot, 16.0);
            }
        } else {
            if (forwardDot > 0.5) {
                out[0] = strengthFromDelta(forwardDot, 12.0);
            } else if (forwardDot < -0.5) {
                out[1] = strengthFromDelta(-forwardDot, 12.0);
            }
            if (rightDot < -0.75) {
                out[2] = strengthFromDelta(-rightDot, 12.0);
            } else if (rightDot > 0.75) {
                out[3] = strengthFromDelta(rightDot, 12.0);
            }
            if (upDot > 0.75) {
                out[4] = strengthFromDelta(upDot, 12.0);
            } else if (upDot < -0.75) {
                out[5] = strengthFromDelta(-upDot, 12.0);
            }
        }
    }

    private static int strengthFromDelta(double delta, double fullScale) {
        double scaled = Math.min(1.0, Math.abs(delta) / fullScale);
        return Math.max(1, (int) Math.round(scaled * 15.0));
    }

    private void advanceInstruction() {
        instructionIndex++;
        waitTicksRemaining = 0;
        pulseTicksRemaining = 0;
        pathComputed = false;
        activePath.clear();
    }
}
