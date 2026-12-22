package com.panda.createnavigated.route.nav;

import com.panda.createnavigated.block.OnboardNavControllerBlock;
import com.panda.createnavigated.blockentity.OnboardNavControllerBlockEntity;
import com.panda.createnavigated.blockentity.OnboardNavControllerBlockEntity.RadarTarget;
import com.panda.createnavigated.item.RoutePlanItem;
import com.panda.createnavigated.route.ControlMode;
import com.panda.createnavigated.route.RouteConfig;
import com.panda.createnavigated.route.RouteInstruction;
import com.panda.createnavigated.route.RouteMode;
import com.panda.createnavigated.route.RoutePlanData;
import com.panda.createnavigated.route.nav.RoutePathfinder.PathResult;
import com.panda.createnavigated.route.nav.SablePoseHelper.WorldPose;
import com.panda.createnavigated.storage.StorageDiskData.MapEntry;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Server-ticked instruction executor for OnboardNavControllerBlockEntity.
 * Supports STANDARD 6-channel mode and PLANE 4-channel flight mode, 8-way road-following A*
 * with pure-pursuit lookahead and dynamic replanning, Standard 3D cruising, Ballistic 3D
 * parabolic arcs, and Stanley-style centerline MAP_ROAD tracking.
 */
public class NavControllerRunner {

    private static final int MAP_ROAD_START_GRACE_TILES = 12;
    private static final double MAP_ROAD_LEAVE_START_DIST_SQR = 36.0; // 6 blocks
    private static final double MAP_ROAD_LOOP_CLOSE_DIST_SQR = 9.0;   // 3 blocks
    private static final int MAP_ROAD_MAX_TICKS = 2400;
    private static final int MAP_ROAD_LOST_REVERSE_MAX_TICKS = 60;
    private static final int MAP_ROAD_LOST_STOP_TICKS = 80;

    // MAP_ROAD tracking parameters (Stanley controller: heading error + cross-track term)
    private static final double[] MAP_ROAD_LOOKAHEAD_DISTANCES = {0.0, 1.0, 2.0, 3.0, 4.5, 6.0};
    private static final double[] MAP_ROAD_LOOKAHEAD_WEIGHTS   = {2.0, 2.0, 1.6, 1.2, 0.8, 0.4};
    private static final double MAP_ROAD_MAX_HALF_WIDTH = 6.0;
    private static final double MAP_ROAD_PROBE_STEP = 0.25;
    private static final double STANLEY_CROSS_TRACK_GAIN = 0.85;
    private static final double MAP_ROAD_STEER_DEADZONE_RAD = 0.08; // ~4.6 deg
    private static final double MAP_ROAD_STEER_HYSTERESIS_RAD = 0.03;
    private static final double MAP_ROAD_FULL_STEER_RAD = 0.65;     // ~37 deg
    private static final int MAP_ROAD_CRUISE_THROTTLE = 8;
    private static final int MAP_ROAD_CURVE_THROTTLE = 5;
    private static final int MAP_ROAD_CRAWL_THROTTLE = 3;

    // Road surface vertical scan relative to floor(controllerY) - 1 (supports tall chassis + 1-block ramps)
    private static final int[] ROAD_SURFACE_Y_OFFSETS = {0, -1, -2, -3, -4, 1, -5};

    // Waypoint travel & pure-pursuit parameters
    private static final double PURE_PURSUIT_BASE_LOOKAHEAD = 2.6;
    private static final double PURE_PURSUIT_MAX_LOOKAHEAD = 3.5;
    private static final double WAYPOINT_PASS_RADIUS = 1.5;
    private static final double REPLAN_FRONTIER_DIST_SQR = 25.0; // 5 blocks from partial path end
    private static final double REPLAN_OFF_PATH_DIST_SQR = 36.0; // 6 blocks drift from nearest node
    private static final int REPLAN_OFF_PATH_COOLDOWN = 20;
    private static final int REPLAN_MAP_GROWTH_COOLDOWN = 40;
    private static final int REPLAN_MAP_GROWTH_THRESHOLD = 12;

    // Angle-based steering for STANDARD mode
    private static final double STEER_DEADZONE_RAD = 0.06; // ~3.4 deg
    private static final double STEER_FULL_LOCK_RAD = Math.PI * 0.25; // 45 deg
    private static final double TURN_SLOW_ANGLE_RAD = 0.25;  // ~14 deg
    private static final double TURN_SHARP_ANGLE_RAD = 0.60; // ~34 deg

    // Ackermann forward-bias & direction hysteresis (prevents forward/reverse rocking)
    private static final int MIN_DIR_HOLD_TICKS = 12;
    private static final double REVERSE_ENTER_DOT_NORM = -0.55;
    private static final double REVERSE_ENTER_DIST = 1.5;
    private static final double FORWARD_RESUME_DOT_NORM = 0.05;
    private static final int ACKERMANN_TURN_CREEP = 3;

    private int instructionIndex = 0;
    private int waitTicksRemaining = 0;
    private int loopCounter = 0;
    private int pulseTicksRemaining = 0;
    private int pulseStrength = 0;

    // Active path state
    private boolean pathComputed = false;
    private boolean pathIsPartial = false;
    private int lastPlannedMapSize = 0;
    private int replanCooldownTicks = 0;
    private final List<BlockPos> activePath = new ArrayList<>();
    private int pathIndex = 0;

    // FOLLOW_RADAR state
    private int followRadarTicks = 0;
    private int radarReplanCooldown = 0;
    private @org.jetbrains.annotations.Nullable BlockPos lastRadarGoalPos = null;

    // MAP_ROAD state
    private BlockPos mapRoadStartPos = null;
    private boolean mapRoadLeftStart = false;
    private int mapRoadTicks = 0;
    private int roadLostTicks = 0;
    private int lastSteerDir = 0; // -1 = left, 0 = straight, +1 = right (for deadzone hysteresis)
    private int driveDir = 0;     // +1 = forward, -1 = reverse, 0 = idle
    private int dirHoldTicks = 0; // minimum ticks to hold driveDir before flipping
    private final Set<BlockPos> visitedRoadTiles = new HashSet<>();

    private record RoadSlice(double centerOffset, double width, double leftBoundary, double rightBoundary) {}

    public void reset() {
        instructionIndex = 0;
        waitTicksRemaining = 0;
        loopCounter = 0;
        pulseTicksRemaining = 0;
        pulseStrength = 0;
        clearPathState();
        resetMapRoadState();
        followRadarTicks = 0;
        driveDir = 0;
        dirHoldTicks = 0;
    }

    private void clearPathState() {
        pathComputed = false;
        pathIsPartial = false;
        lastPlannedMapSize = 0;
        replanCooldownTicks = 0;
        activePath.clear();
        pathIndex = 0;
        lastRadarGoalPos = null;
        radarReplanCooldown = 0;
    }

    private void resetMapRoadState() {
        mapRoadStartPos = null;
        mapRoadLeftStart = false;
        mapRoadTicks = 0;
        roadLostTicks = 0;
        lastSteerDir = 0;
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
                    clearPathState();
                    resetMapRoadState();
                    followRadarTicks = 0;
                    driveDir = 0;
                    dirHoldTicks = 0;
                } else {
                    loopCounter = 0;
                    advanceInstruction();
                }
            }
            case MAP_ROAD -> handleMapRoad(level, controller, config, rawOutputs);
            case FOLLOW_RADAR -> handleFollowRadar(level, controller, config, inst.value(), inst.extraValue(), rawOutputs);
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
        Vec3 worldPos = wp.position();
        BlockPos current = BlockPos.containing(worldPos);
        boolean is2D = config.mode() == RouteMode.MODE_2D;

        if (replanCooldownTicks > 0) {
            replanCooldownTicks--;
        }

        double finalRadius = config.arrivalRadius();
        double finalRadiusSqr = finalRadius * finalRadius;
        Vec3 goalCenter = Vec3.atCenterOf(goal);
        double distToGoalSqr = is2D
                ? horizDistSqr(worldPos, goalCenter)
                : worldPos.distanceToSqr(goalCenter);

        if (distToGoalSqr <= finalRadiusSqr) {
            advanceInstruction();
            return;
        }

        if (!pathComputed) {
            computePath(level, controller, config, current, goal);
        } else if (is2D && shouldReplan2D(level, controller, worldPos)) {
            computePath(level, controller, config, current, goal);
        }

        if (activePath.isEmpty()) {
            steerToward(wp, goalCenter, config.controlMode(), out);
            return;
        }

        if (!is2D) {
            double stepRadius = Math.min(finalRadius, 3.0);
            while (pathIndex < activePath.size()) {
                boolean isFinalNode = (pathIndex == activePath.size() - 1);
                double radius = isFinalNode ? finalRadius : stepRadius;
                Vec3 nodeCenter = Vec3.atCenterOf(activePath.get(pathIndex));
                if (worldPos.distanceToSqr(nodeCenter) <= radius * radius) {
                    pathIndex++;
                } else {
                    break;
                }
            }
            if (pathIndex >= activePath.size()) {
                advanceInstruction();
                return;
            }
            steerToward(wp, Vec3.atCenterOf(activePath.get(pathIndex)), config.controlMode(), out);
            return;
        }

        // MODE_2D pure-pursuit path following with horizontal XZ distances
        advancePathIndex2D(worldPos);

        if (pathIndex >= activePath.size()) {
            if (pathIsPartial) {
                computePath(level, controller, config, current, goal);
                if (activePath.isEmpty()) {
                    steerToward(wp, goalCenter, config.controlMode(), out);
                    return;
                }
            } else {
                // Reached last planned node but still outside arrivalRadius -> steer directly to goal
                steerToward(wp, goalCenter, config.controlMode(), out);
                return;
            }
        }

        double lookaheadDist = Math.min(PURE_PURSUIT_MAX_LOOKAHEAD, Math.max(PURE_PURSUIT_BASE_LOOKAHEAD, finalRadius * 0.85));
        Vec3 target = samplePurePursuitTarget2D(worldPos, lookaheadDist);

        // Apply gentle road-centerline assist when cruising along mapped roads in STANDARD mode
        if (config.controlMode() == ControlMode.STANDARD
                && !config.roadBlocks().isEmpty()
                && distToGoalSqr > (finalRadius + 2.0) * (finalRadius + 2.0)) {
            target = applyRoadCenterlineAssist(level, config, wp, worldPos, target);
        }

        steerToward(wp, target, config.controlMode(), out);
    }

    private void computePath(
            ServerLevel level,
            OnboardNavControllerBlockEntity controller,
            RouteConfig config,
            BlockPos current,
            BlockPos goal
    ) {
        activePath.clear();
        pathIndex = 0;
        if (config.mode() == RouteMode.MODE_2D) {
            Map<BlockPos, MapEntry> snapshot = controller.getKnownMapSnapshot(level);
            PathResult result = RoutePathfinder.find2DPathResult(current, goal, config, snapshot::get);
            activePath.addAll(result.waypoints());
            pathIsPartial = !result.complete();
            lastPlannedMapSize = snapshot.size();
            replanCooldownTicks = REPLAN_OFF_PATH_COOLDOWN;
        } else if (config.ballisticTrajectory()) {
            activePath.addAll(BallisticArc.sample(current, goal, config.cruisingAltitude(), 12));
            pathIsPartial = false;
        } else {
            BlockPos ascend = new BlockPos(current.getX(), config.cruisingAltitude(), current.getZ());
            BlockPos cruise = new BlockPos(goal.getX(), config.cruisingAltitude(), goal.getZ());
            activePath.add(ascend);
            activePath.add(cruise);
            activePath.add(goal.immutable());
            pathIsPartial = false;
        }
        pathComputed = true;
    }

    private boolean shouldReplan2D(ServerLevel level, OnboardNavControllerBlockEntity controller, Vec3 worldPos) {
        if (activePath.isEmpty()) {
            return replanCooldownTicks <= 0;
        }

        // Approaching end of a partial (node-capped) path -> extend route from current position
        if (pathIsPartial) {
            Vec3 frontier = Vec3.atCenterOf(activePath.get(activePath.size() - 1));
            if (horizDistSqr(worldPos, frontier) <= REPLAN_FRONTIER_DIST_SQR) {
                return true;
            }
        }

        if (replanCooldownTicks > 0) {
            return false;
        }

        // Drifted far off the nearest remaining waypoint -> replan
        double minDistSqr = Double.POSITIVE_INFINITY;
        int searchStart = Math.max(0, pathIndex);
        int searchEnd = Math.min(activePath.size(), searchStart + 16);
        for (int i = searchStart; i < searchEnd; i++) {
            double d = horizDistSqr(worldPos, Vec3.atCenterOf(activePath.get(i)));
            if (d < minDistSqr) {
                minDistSqr = d;
            }
        }
        if (minDistSqr > REPLAN_OFF_PATH_DIST_SQR) {
            return true;
        }

        // Replan if sensors significantly expanded the known map (e.g., new roads or obstacles ahead)
        int currentMapSize = controller.getKnownMapSize(level);
        if (currentMapSize >= lastPlannedMapSize + REPLAN_MAP_GROWTH_THRESHOLD) {
            replanCooldownTicks = REPLAN_MAP_GROWTH_COOLDOWN;
            return true;
        }

        return false;
    }

    private void advancePathIndex2D(Vec3 worldPos) {
        if (activePath.isEmpty()) return;

        // First snap forward to the closest remaining waypoint within a small window to prevent backtracking
        int bestIdx = pathIndex;
        double bestDistSqr = Double.POSITIVE_INFINITY;
        int windowEnd = Math.min(activePath.size(), pathIndex + 8);
        for (int i = pathIndex; i < windowEnd; i++) {
            double d = horizDistSqr(worldPos, Vec3.atCenterOf(activePath.get(i)));
            if (d < bestDistSqr) {
                bestDistSqr = d;
                bestIdx = i;
            }
        }
        pathIndex = bestIdx;

        // Advance past waypoints already reached within WAYPOINT_PASS_RADIUS (never consume final node here)
        double passRadiusSqr = WAYPOINT_PASS_RADIUS * WAYPOINT_PASS_RADIUS;
        while (pathIndex < activePath.size() - 1) {
            Vec3 nodeCenter = Vec3.atCenterOf(activePath.get(pathIndex));
            if (horizDistSqr(worldPos, nodeCenter) <= passRadiusSqr) {
                pathIndex++;
            } else {
                break;
            }
        }
    }

    private Vec3 samplePurePursuitTarget2D(Vec3 worldPos, double lookaheadDist) {
        int lastIdx = activePath.size() - 1;
        Vec3 prev = worldPos;
        double accumulated = 0.0;

        for (int i = pathIndex; i <= lastIdx; i++) {
            Vec3 curr = Vec3.atCenterOf(activePath.get(i));
            double segLen = Math.hypot(curr.x - prev.x, curr.z - prev.z);
            if (accumulated + segLen >= lookaheadDist && segLen > 1e-4) {
                double t = (lookaheadDist - accumulated) / segLen;
                return new Vec3(
                        prev.x + (curr.x - prev.x) * t,
                        curr.y,
                        prev.z + (curr.z - prev.z) * t
                );
            }
            accumulated += segLen;
            prev = curr;
        }
        return Vec3.atCenterOf(activePath.get(lastIdx));
    }

    /**
     * When following a 2D A* path on configured road blocks, nudges the pure-pursuit target
     * toward the measured road centerline as long as the road direction agrees with the path
     * (so intersections and off-road docks still follow A* cleanly).
     */
    private Vec3 applyRoadCenterlineAssist(
            ServerLevel level,
            RouteConfig config,
            WorldPose wp,
            Vec3 worldPos,
            Vec3 pursuitTarget
    ) {
        Vec3 forwardXZ = horizontalUnit(wp.forward(), new Vec3(0, 0, -1));
        Vec3 rightXZ = horizontalRight(wp, forwardXZ);
        Vec3 toTargetXZ = horizontalUnit(pursuitTarget.subtract(worldPos), forwardXZ);

        // Only assist if the target is roughly in front/along the rover's travel direction
        if (toTargetXZ.dot(forwardXZ) < 0.35) {
            return pursuitTarget;
        }

        RoadSlice nearSlice = findRoadSlice(level, config, worldPos, rightXZ);
        if (nearSlice == null) {
            return pursuitTarget;
        }

        Vec3 aheadCenter = worldPos.add(forwardXZ.scale(2.0));
        RoadSlice aheadSlice = findRoadSlice(level, config, aheadCenter, rightXZ);
        if (aheadSlice == null) {
            return pursuitTarget;
        }

        Vec3 cNear = worldPos.add(rightXZ.scale(nearSlice.centerOffset()));
        Vec3 cAhead = aheadCenter.add(rightXZ.scale(aheadSlice.centerOffset()));
        Vec3 roadDir = horizontalUnit(cAhead.subtract(cNear), forwardXZ);

        // Verify the road heading agrees with where A* wants to go (don't override intersection turns)
        if (roadDir.dot(toTargetXZ) < 0.5) {
            return pursuitTarget;
        }

        // Shift target laterally toward the road centerline
        double desiredOffset = 0.65 * aheadSlice.centerOffset() + 0.35 * nearSlice.centerOffset();
        double targetLat = pursuitTarget.subtract(worldPos).dot(rightXZ);
        double clampedCorrection = Math.max(-1.5, Math.min(1.5, desiredOffset - targetLat));
        return pursuitTarget.add(rightXZ.scale(clampedCorrection * 0.65));
    }

    private void handleFollowRadar(
            ServerLevel level,
            OnboardNavControllerBlockEntity controller,
            RouteConfig config,
            int standoffDistance,
            int timeoutSeconds,
            int[] out
    ) {
        followRadarTicks++;
        if (timeoutSeconds > 0 && followRadarTicks >= timeoutSeconds * 20) {
            advanceInstruction();
            return;
        }
        if (radarReplanCooldown > 0) {
            radarReplanCooldown--;
        }

        RadarTarget target = controller.getActiveRadarTarget(level);
        if (target == null) {
            // No active radar lock yet: hold safely
            return;
        }

        WorldPose wp = SablePoseHelper.resolveWorldPose(
                level, controller.getBlockPos(), controller.getBlockState(), OnboardNavControllerBlock.FACING
        );
        Vec3 worldPos = wp.position();
        Vec3 targetPos = target.position();
        boolean is2D = config.mode() == RouteMode.MODE_2D;

        double dist = is2D
                ? Math.sqrt(horizDistSqr(worldPos, targetPos))
                : worldPos.distanceTo(targetPos);

        // Hold position once inside standoff distance
        if (standoffDistance > 0 && dist <= standoffDistance) {
            return;
        }

        Vec3 aimPos = targetPos;
        if (is2D && config.controlMode() == ControlMode.STANDARD && !config.roadBlocks().isEmpty() && dist > Math.max(10.0, standoffDistance + 4.0)) {
            BlockPos targetBlock = BlockPos.containing(targetPos);
            boolean targetMoved = lastRadarGoalPos == null || lastRadarGoalPos.distManhattan(targetBlock) > 3;
            if (!pathComputed || (targetMoved && radarReplanCooldown <= 0)) {
                computePath(level, controller, config, BlockPos.containing(worldPos), targetBlock);
                lastRadarGoalPos = targetBlock.immutable();
                radarReplanCooldown = 15;
            } else if (shouldReplan2D(level, controller, worldPos)) {
                computePath(level, controller, config, BlockPos.containing(worldPos), targetBlock);
                lastRadarGoalPos = targetBlock.immutable();
                radarReplanCooldown = 15;
            }
            if (!activePath.isEmpty()) {
                advancePathIndex2D(worldPos);
                if (pathIndex < activePath.size()) {
                    double lookahead = Math.min(PURE_PURSUIT_MAX_LOOKAHEAD, PURE_PURSUIT_BASE_LOOKAHEAD);
                    aimPos = samplePurePursuitTarget2D(worldPos, lookahead);
                    aimPos = applyRoadCenterlineAssist(level, config, wp, worldPos, aimPos);
                }
            }
        }

        steerToward(wp, aimPos, config.controlMode(), out);

        // Smooth deceleration as we approach standoff distance in STANDARD mode
        if (config.controlMode() == ControlMode.STANDARD && standoffDistance > 0 && dist <= standoffDistance + 2.5) {
            int maxCreep = Math.max(ACKERMANN_TURN_CREEP, (int) Math.ceil((dist - standoffDistance) * 2.0));
            out[0] = Math.min(out[0], maxCreep);
            out[1] = Math.min(out[1], maxCreep);
        }
    }

    private void handleMapRoad(ServerLevel level, OnboardNavControllerBlockEntity controller, RouteConfig config, int[] out) {
        WorldPose wp = SablePoseHelper.resolveWorldPose(
                level, controller.getBlockPos(), controller.getBlockState(), OnboardNavControllerBlock.FACING
        );
        Vec3 worldPos = wp.position();
        BlockPos pos = BlockPos.containing(worldPos);
        if (mapRoadStartPos == null) {
            mapRoadStartPos = pos.immutable();
            mapRoadLeftStart = false;
            mapRoadTicks = 0;
            roadLostTicks = 0;
            lastSteerDir = 0;
            visitedRoadTiles.clear();
        }
        mapRoadTicks++;

        // Record actual road surface blocks underneath the controller (works for elevated chassis)
        boolean hasRoadFilter = !config.roadBlocks().isEmpty();
        int scanRange = hasRoadFilter ? 2 : 1;
        for (int dx = -scanRange; dx <= scanRange; dx++) {
            for (int dz = -scanRange; dz <= scanRange; dz++) {
                BlockPos roadPos = findRoadSurfaceBelow(level, config, worldPos.x + dx, worldPos.y, worldPos.z + dz);
                if (roadPos == null) continue;
                BlockState bs = level.getBlockState(roadPos);
                if (bs.isAir()) continue;
                ResourceLocation id = BuiltInRegistries.BLOCK.getKey(bs.getBlock());
                boolean solid = !bs.getCollisionShape(level, roadPos).isEmpty();
                controller.recordSeenBlock(level, roadPos, id, solid);
                visitedRoadTiles.add(roadPos.immutable());
            }
        }

        if (config.controlMode() == ControlMode.STANDARD) {
            applyMapRoadSteering(level, config, worldPos, wp, out);
        }

        double startDistSqr = horizDistSqr(worldPos, Vec3.atCenterOf(mapRoadStartPos));
        if (startDistSqr >= MAP_ROAD_LEAVE_START_DIST_SQR) {
            mapRoadLeftStart = true;
        }

        boolean closedLoop = mapRoadLeftStart
                && visitedRoadTiles.size() >= MAP_ROAD_START_GRACE_TILES
                && mapRoadTicks > 40
                && startDistSqr <= MAP_ROAD_LOOP_CLOSE_DIST_SQR;
        boolean diskFull = controller.isStorageDiskFull();
        boolean lostTimeout = roadLostTicks > MAP_ROAD_LOST_STOP_TICKS;

        if (closedLoop || diskFull || lostTimeout || mapRoadTicks > MAP_ROAD_MAX_TICKS) {
            resetMapRoadState();
            driveDir = 0;
            dirHoldTicks = 0;
            advanceInstruction();
        }
    }

    /**
     * Stanley-style multi-slice road centerline tracking:
     * - Probes road edges perpendicular to rover heading at 0..6 blocks ahead using symmetric
     *   half-step offsets so Minecraft block boundaries introduce zero bias on straight roads.
     * - Combines road tangent heading error and cross-track offset to eliminate S-curve weaving.
     * - Proactively slows down for upcoming curves and reverses gently to recover if a sharp
     *   corner is overshot.
     */
    private void applyMapRoadSteering(ServerLevel level, RouteConfig config, Vec3 worldPos, WorldPose wp, int[] out) {
        Vec3 forwardXZ = horizontalUnit(wp.forward(), new Vec3(0, 0, -1));
        Vec3 rightXZ = horizontalRight(wp, forwardXZ);

        double nearOffsetSum = 0.0;
        double nearWeight = 0.0;
        double nearWidthSum = 0.0;
        Vec3 nearCenterSum = Vec3.ZERO;

        double aheadOffsetSum = 0.0;
        double aheadWeight = 0.0;
        Vec3 aheadCenterSum = Vec3.ZERO;
        double maxAheadWidth = 0.0;

        boolean roadStraightAheadNear = false;
        boolean roadLostAhead = false;
        boolean foundAny = false;
        Vec3 firstCenter = null;
        Vec3 lastCenter = null;
        double firstOffset = 0.0;
        double lastDist = -1.0;

        for (int i = 0; i < MAP_ROAD_LOOKAHEAD_DISTANCES.length; i++) {
            double dist = MAP_ROAD_LOOKAHEAD_DISTANCES[i];
            double weight = MAP_ROAD_LOOKAHEAD_WEIGHTS[i];
            Vec3 sampleCenter = worldPos.add(forwardXZ.scale(dist));

            RoadSlice slice = findRoadSlice(level, config, sampleCenter, rightXZ);
            if (slice != null) {
                foundAny = true;
                Vec3 centerPoint = sampleCenter.add(rightXZ.scale(slice.centerOffset()));
                if (firstCenter == null) {
                    firstCenter = centerPoint;
                    firstOffset = slice.centerOffset();
                }
                lastCenter = centerPoint;
                lastDist = dist;

                if (dist <= 1.5) {
                    nearOffsetSum += slice.centerOffset() * weight;
                    nearWidthSum += slice.width() * weight;
                    nearCenterSum = nearCenterSum.add(centerPoint.scale(weight));
                    nearWeight += weight;
                } else if (dist <= 4.5) {
                    aheadOffsetSum += slice.centerOffset() * weight;
                    aheadCenterSum = aheadCenterSum.add(centerPoint.scale(weight));
                    aheadWeight += weight;
                    if (slice.width() > maxAheadWidth) {
                        maxAheadWidth = slice.width();
                    }
                }

                if (dist >= 1.5 && dist <= 3.5 && Math.abs(slice.centerOffset()) <= 1.0) {
                    roadStraightAheadNear = true;
                }
            } else if (dist >= 1.5 && dist <= 3.5) {
                roadLostAhead = true;
            }
        }

        if (!foundAny) {
            roadLostTicks++;
            if (roadLostTicks <= MAP_ROAD_LOST_REVERSE_MAX_TICKS) {
                RoadSlice behind = findRoadBehind(level, config, worldPos, forwardXZ, rightXZ);
                if (behind != null) {
                    // Gently reverse back onto the road with Ackermann reverse steering inversion
                    out[0] = 0;
                    out[1] = ACKERMANN_TURN_CREEP;
                    double recoverOffset = behind.centerOffset();
                    if (recoverOffset < -0.25) {
                        out[3] = Math.max(4, Math.min(12, (int) Math.round(Math.abs(recoverOffset) * 5.0)));
                    } else if (recoverOffset > 0.25) {
                        out[2] = Math.max(4, Math.min(12, (int) Math.round(Math.abs(recoverOffset) * 5.0)));
                    }
                    driveDir = -1;
                    return;
                }
            }
            // No road visible ahead or behind: stop pushing forward and wait for recovery timeout
            out[0] = 0;
            out[1] = 0;
            return;
        }

        roadLostTicks = 0;

        double nearOffset = nearWeight > 0.0 ? (nearOffsetSum / nearWeight) : firstOffset;
        double nearWidth = nearWeight > 0.0 ? (nearWidthSum / nearWeight) : 3.0;
        Vec3 nearCenter = nearWeight > 0.0 ? nearCenterSum.scale(1.0 / nearWeight) : firstCenter;
        Vec3 aheadCenter = aheadWeight > 0.0 ? aheadCenterSum.scale(1.0 / aheadWeight) : lastCenter;

        // Compute tangent direction of the road from near -> ahead centerline points
        Vec3 tangentDelta = aheadCenter.subtract(nearCenter);
        double headingError = 0.0;
        if (tangentDelta.x * tangentDelta.x + tangentDelta.z * tangentDelta.z >= 0.25) {
            Vec3 roadDir = horizontalUnit(tangentDelta, forwardXZ);
            headingError = Math.atan2(roadDir.dot(rightXZ), roadDir.dot(forwardXZ));
        } else if (aheadWeight > 0.0) {
            double aheadOffset = aheadOffsetSum / aheadWeight;
            headingError = Math.atan2(aheadOffset - nearOffset, Math.max(1.5, lastDist));
        }

        // Stanley law: combine road heading error with cross-track centering error.
        // Sign convention: positive = steer RIGHT (out[3]), negative = steer LEFT (out[2]).
        double crossTrackTerm = Math.atan2(STANLEY_CROSS_TRACK_GAIN * nearOffset, 1.0);
        double steerAngle = clamp(headingError + crossTrackTerm, -Math.PI * 0.5, Math.PI * 0.5);

        // At a wide sudden expansion (T-junction / 90-degree corner), gently commit if nearly centered
        if (maxAheadWidth > nearWidth + 1.5 && Math.abs(steerAngle) < MAP_ROAD_STEER_DEADZONE_RAD && lastSteerDir != 0) {
            steerAngle = lastSteerDir * 0.35;
        }

        double absAngle = Math.abs(steerAngle);
        double absNear = Math.abs(nearOffset);
        double activeDeadzone = lastSteerDir == 0
                ? MAP_ROAD_STEER_DEADZONE_RAD
                : Math.max(0.03, MAP_ROAD_STEER_DEADZONE_RAD - MAP_ROAD_STEER_HYSTERESIS_RAD);

        if (absAngle > activeDeadzone) {
            int steerPower = angleToSteerStrength(absAngle, MAP_ROAD_FULL_STEER_RAD);
            if (roadLostAhead && !roadStraightAheadNear) {
                steerPower = Math.max(steerPower, 12);
            }
            if (steerAngle < 0.0) {
                out[2] = steerPower; // steer left
                lastSteerDir = -1;
            } else {
                out[3] = steerPower; // steer right
                lastSteerDir = 1;
            }
        } else if (roadLostAhead && !roadStraightAheadNear && lastSteerDir != 0) {
            // Road ends right ahead: keep committing strongly in the previous turn direction
            if (lastSteerDir < 0) {
                out[2] = 12;
            } else {
                out[3] = 12;
            }
        } else {
            lastSteerDir = 0;
        }

        // Proactive curve throttle control (always keeps at least creep speed so Ackermann wheels turn)
        if ((roadLostAhead && !roadStraightAheadNear) || absAngle > 0.55 || absNear > 1.2) {
            out[0] = Math.max(MAP_ROAD_CRAWL_THROTTLE, ACKERMANN_TURN_CREEP);
        } else if (absAngle > 0.25 || absNear > 0.55) {
            out[0] = MAP_ROAD_CURVE_THROTTLE;
        } else {
            out[0] = MAP_ROAD_CRUISE_THROTTLE;
        }
        out[1] = 0;
        if (driveDir != 1) {
            driveDir = 1;
            dirHoldTicks = MIN_DIR_HOLD_TICKS;
        } else if (dirHoldTicks > 0) {
            dirHoldTicks--;
        }
    }

    private RoadSlice findRoadBehind(ServerLevel level, RouteConfig config, Vec3 worldPos, Vec3 forwardXZ, Vec3 rightXZ) {
        double[] backDists = {1.0, 2.0, 3.0};
        for (double dist : backDists) {
            RoadSlice slice = findRoadSlice(level, config, worldPos.add(forwardXZ.scale(-dist)), rightXZ);
            if (slice != null) {
                return slice;
            }
        }
        return null;
    }

    /**
     * Probes laterally along rightXZ around sampleCenter using symmetric half-step offsets
     * ((k + 0.5) * step) so exact integer Minecraft block boundaries produce zero bias.
     * Returns signed centerline offset (positive = right, negative = left).
     */
    private RoadSlice findRoadSlice(ServerLevel level, RouteConfig config, Vec3 sampleCenter, Vec3 rightXZ) {
        double refY = sampleCenter.y;
        double halfStep = MAP_ROAD_PROBE_STEP * 0.5;
        boolean centerIsRoad = findRoadSurfaceBelow(level, config, sampleCenter.x, refY, sampleCenter.z) != null;

        if (centerIsRoad) {
            double leftBoundary = -halfStep;
            for (double lat = -halfStep; lat >= -MAP_ROAD_MAX_HALF_WIDTH; lat -= MAP_ROAD_PROBE_STEP) {
                Vec3 p = sampleCenter.add(rightXZ.scale(lat));
                if (findRoadSurfaceBelow(level, config, p.x, refY, p.z) != null) {
                    leftBoundary = lat - halfStep;
                } else {
                    break;
                }
            }
            double rightBoundary = halfStep;
            for (double lat = halfStep; lat <= MAP_ROAD_MAX_HALF_WIDTH; lat += MAP_ROAD_PROBE_STEP) {
                Vec3 p = sampleCenter.add(rightXZ.scale(lat));
                if (findRoadSurfaceBelow(level, config, p.x, refY, p.z) != null) {
                    rightBoundary = lat + halfStep;
                } else {
                    break;
                }
            }
            return new RoadSlice(0.5 * (leftBoundary + rightBoundary), rightBoundary - leftBoundary, leftBoundary, rightBoundary);
        }

        // Center is off the road: search symmetrically outward for the nearest road strip
        double bestHit = 0.0;
        boolean hit = false;
        for (double lat = halfStep; lat <= MAP_ROAD_MAX_HALF_WIDTH; lat += MAP_ROAD_PROBE_STEP) {
            Vec3 pRight = sampleCenter.add(rightXZ.scale(lat));
            boolean rightHit = findRoadSurfaceBelow(level, config, pRight.x, refY, pRight.z) != null;
            Vec3 pLeft = sampleCenter.add(rightXZ.scale(-lat));
            boolean leftHit = findRoadSurfaceBelow(level, config, pLeft.x, refY, pLeft.z) != null;

            if (rightHit || leftHit) {
                if (rightHit && !leftHit) {
                    bestHit = lat;
                } else if (leftHit && !rightHit) {
                    bestHit = -lat;
                } else {
                    // Exact tie: stick with previous steering side if available
                    bestHit = lastSteerDir < 0 ? -lat : lat;
                }
                hit = true;
                break;
            }
        }
        if (!hit) {
            return null;
        }

        double leftBoundary = bestHit - halfStep;
        for (double lat = bestHit - MAP_ROAD_PROBE_STEP; lat >= bestHit - MAP_ROAD_MAX_HALF_WIDTH; lat -= MAP_ROAD_PROBE_STEP) {
            Vec3 p = sampleCenter.add(rightXZ.scale(lat));
            if (findRoadSurfaceBelow(level, config, p.x, refY, p.z) != null) {
                leftBoundary = lat - halfStep;
            } else {
                break;
            }
        }
        double rightBoundary = bestHit + halfStep;
        for (double lat = bestHit + MAP_ROAD_PROBE_STEP; lat <= bestHit + MAP_ROAD_MAX_HALF_WIDTH; lat += MAP_ROAD_PROBE_STEP) {
            Vec3 p = sampleCenter.add(rightXZ.scale(lat));
            if (findRoadSurfaceBelow(level, config, p.x, refY, p.z) != null) {
                rightBoundary = lat + halfStep;
            } else {
                break;
            }
        }
        return new RoadSlice(0.5 * (leftBoundary + rightBoundary), rightBoundary - leftBoundary, leftBoundary, rightBoundary);
    }

    private BlockPos findRoadSurfaceBelow(ServerLevel level, RouteConfig config, double x, double refY, double z) {
        int bx = (int) Math.floor(x);
        int bz = (int) Math.floor(z);
        int baseY = (int) Math.floor(refY) - 1;
        boolean hasRoadFilter = !config.roadBlocks().isEmpty();
        for (int dy : ROAD_SURFACE_Y_OFFSETS) {
            BlockPos candidate = new BlockPos(bx, baseY + dy, bz);
            if (!level.isLoaded(candidate)) continue;
            BlockState bs = level.getBlockState(candidate);
            if (bs.isAir()) continue;
            ResourceLocation id = BuiltInRegistries.BLOCK.getKey(bs.getBlock());
            if (hasRoadFilter) {
                if (config.isRoadBlock(id)) {
                    return candidate;
                }
            } else if (!bs.getCollisionShape(level, candidate).isEmpty()) {
                return candidate;
            }
        }
        return null;
    }

    private static Vec3 horizontalUnit(Vec3 vec, Vec3 fallback) {
        Vec3 h = new Vec3(vec.x, 0.0, vec.z);
        double lenSqr = h.lengthSqr();
        if (lenSqr < 1e-6) {
            return fallback;
        }
        return h.scale(1.0 / Math.sqrt(lenSqr));
    }

    private static Vec3 horizontalRight(WorldPose wp, Vec3 forwardXZ) {
        // In Minecraft coordinates: NORTH = (0, 0, -1), EAST (right) = (1, 0, 0) = (-fz, 0, fx)
        return horizontalUnit(wp.right(), new Vec3(-forwardXZ.z, 0.0, forwardXZ.x));
    }

    private static double horizDistSqr(Vec3 a, Vec3 b) {
        double dx = a.x - b.x;
        double dz = a.z - b.z;
        return dx * dx + dz * dz;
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
            if (dirHoldTicks > 0) {
                dirHoldTicks--;
            }

            Vec3 forwardXZ = horizontalUnit(wp.forward(), new Vec3(0, 0, -1));
            Vec3 rightXZ = horizontalRight(wp, forwardXZ);
            Vec3 toTargetXZ = new Vec3(toTarget.x, 0.0, toTarget.z);
            double horizLen = toTargetXZ.length();
            double horizFwd = toTargetXZ.dot(forwardXZ);
            double horizRight = toTargetXZ.dot(rightXZ);
            double forwardNorm = horizLen > 1e-4 ? horizFwd / horizLen : 1.0;

            boolean stronglyBehind = forwardNorm < REVERSE_ENTER_DOT_NORM && forwardDot < -REVERSE_ENTER_DIST;
            int desiredDir = driveDir;
            if (driveDir == -1) {
                if (dirHoldTicks <= 0 && (forwardNorm > FORWARD_RESUME_DOT_NORM || forwardDot > -0.2)) {
                    desiredDir = 1;
                }
            } else if (driveDir == 1) {
                if (dirHoldTicks <= 0 && stronglyBehind) {
                    desiredDir = -1;
                }
            } else {
                desiredDir = stronglyBehind ? -1 : 1;
            }

            if (desiredDir != driveDir) {
                driveDir = desiredDir;
                dirHoldTicks = MIN_DIR_HOLD_TICKS;
            }

            // Angle-based steering gives crisp turning on close sharp bends and steady tracking far away.
            // Preserve Ackermann reverse steering inversion: when reversing, invert steering sign
            // so turning wheels swings the nose toward the target.
            double steerAngle;
            if (horizLen <= 1e-4) {
                steerAngle = 0.0;
            } else if (driveDir == -1) {
                steerAngle = -Math.atan2(horizRight, Math.abs(horizFwd));
            } else {
                steerAngle = Math.atan2(horizRight, horizFwd);
            }

            double absAngle = Math.abs(steerAngle);
            boolean steering = absAngle > STEER_DEADZONE_RAD;

            if (driveDir == 1) {
                int forwardPower = forwardDot > 0.25
                        ? strengthFromDelta(forwardDot, 12.0)
                        : (steering ? ACKERMANN_TURN_CREEP : 0);
                if (forwardPower > 0) {
                    if (absAngle > TURN_SHARP_ANGLE_RAD) {
                        forwardPower = Math.max(ACKERMANN_TURN_CREEP, Math.min(forwardPower, 5));
                    } else if (absAngle > TURN_SLOW_ANGLE_RAD) {
                        forwardPower = Math.max(ACKERMANN_TURN_CREEP, Math.min(forwardPower, 8));
                    }
                }
                out[0] = forwardPower;
                out[1] = 0;
            } else if (driveDir == -1) {
                out[0] = 0;
                out[1] = Math.max(ACKERMANN_TURN_CREEP, strengthFromDelta(-forwardDot, 12.0));
            }

            if (steering) {
                int steerPower = angleToSteerStrength(absAngle, STEER_FULL_LOCK_RAD);
                if (steerAngle < 0.0) {
                    out[2] = steerPower; // steer left
                    out[3] = 0;
                } else {
                    out[2] = 0;
                    out[3] = steerPower; // steer right
                }
            } else {
                out[2] = 0;
                out[3] = 0;
            }

            if (upDot > 0.75) {
                out[4] = strengthFromDelta(upDot, 12.0);
            } else if (upDot < -0.75) {
                out[5] = strengthFromDelta(-upDot, 12.0);
            }
        }
    }

    private static int angleToSteerStrength(double absAngleRad, double fullLockRad) {
        double scaled = Math.min(1.0, absAngleRad / fullLockRad);
        return Math.max(2, (int) Math.round(scaled * 15.0));
    }

    private static int strengthFromDelta(double delta, double fullScale) {
        double scaled = Math.min(1.0, Math.abs(delta) / fullScale);
        return Math.max(1, (int) Math.round(scaled * 15.0));
    }

    private static double clamp(double value, double min, double max) {
        return Math.max(min, Math.min(max, value));
    }

    private void advanceInstruction() {
        instructionIndex++;
        waitTicksRemaining = 0;
        pulseTicksRemaining = 0;
        clearPathState();
        resetMapRoadState();
        followRadarTicks = 0;
        driveDir = 0;
        dirHoldTicks = 0;
    }
}
