package com.panda.createnavigated.route.nav;

import com.panda.createnavigated.route.RouteConfig;
import com.panda.createnavigated.storage.StorageDiskData.MapEntry;
import net.minecraft.core.BlockPos;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.PriorityQueue;
import java.util.Set;
import java.util.function.Function;

/**
 * Bounded 8-way road-following A* pathfinder querying known map entries from
 * the controller's Storage Disk and Route Network shared map.
 * Supports elevated controllers (scanning below chassis height for road blocks),
 * gentle elevation changes, centerline preference, wall clearance, and admissible
 * octile heuristic so paths stay strongly centered on mapped roads.
 */
public final class RoutePathfinder {

    public static final int MAX_NODES = 2048;

    private static final double SQRT2 = Math.sqrt(2.0);
    private static final double COST_ROAD = 1.0;
    private static final double COST_NON_ROAD_MAPPED = 6.0;
    private static final double COST_UNMAPPED_WITH_ROADS = 4.5;
    private static final double COST_MAPPED_NO_ROAD_FILTER = 1.5;
    private static final double COST_UNMAPPED_NO_ROAD_FILTER = 2.5;
    private static final double PENALTY_ROAD_EDGE = 0.35;
    private static final double PENALTY_WALL_ADJACENT = 1.5;
    private static final double PENALTY_TURN = 0.12;
    private static final double PENALTY_ELEVATION = 0.25;

    private static final int[][] DIRS = {
            {1, 0}, {-1, 0}, {0, 1}, {0, -1},
            {1, 1}, {1, -1}, {-1, 1}, {-1, -1}
    };
    private static final int[][] CARDINALS = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}};
    private static final int[] START_FLOOR_OFFSETS = {-1, -2, -3, -4, -5, 0};
    private static final int[] STEP_FLOOR_OFFSETS = {0, -1, 1};

    private RoutePathfinder() {}

    public record PathResult(List<BlockPos> waypoints, boolean complete) {}

    private record Node(BlockPos pos, double fScore) {}

    public static List<BlockPos> find2DPath(
            BlockPos start,
            BlockPos goal,
            RouteConfig config,
            Function<BlockPos, @Nullable MapEntry> mapLookup
    ) {
        PathResult result = find2DPathResult(start, goal, config, mapLookup);
        if (result.waypoints().isEmpty()) {
            return List.of(goal.immutable());
        }
        return result.waypoints();
    }

    public static PathResult find2DPathResult(
            BlockPos start,
            BlockPos goal,
            RouteConfig config,
            Function<BlockPos, @Nullable MapEntry> mapLookup
    ) {
        int goalX = goal.getX();
        int goalZ = goal.getZ();

        if (horizChebyshev(start.getX(), start.getZ(), goalX, goalZ) <= 1) {
            return new PathResult(List.of(goal.immutable()), true);
        }

        boolean hasRoadFilter = !config.roadBlocks().isEmpty();
        int startFloorY = resolveStartFloorY(start, config, mapLookup, hasRoadFilter);
        int clearanceY = Math.max(1, start.getY() - startFloorY);
        BlockPos startNode = new BlockPos(start.getX(), startFloorY, start.getZ());

        PriorityQueue<Node> open = new PriorityQueue<>(Comparator.comparingDouble(Node::fScore));
        Map<BlockPos, BlockPos> cameFrom = new HashMap<>();
        Map<BlockPos, Double> gScore = new HashMap<>();
        Set<BlockPos> closed = new HashSet<>();

        double startH = octileHeuristic(startNode.getX(), startNode.getZ(), goalX, goalZ);
        gScore.put(startNode, 0.0);
        open.add(new Node(startNode, startH));

        BlockPos bestNode = startNode;
        double bestH = startH;
        boolean bestIsRoad = isRoadAt(mapLookup, config, startNode.getX(), startFloorY, startNode.getZ(), hasRoadFilter);
        int expanded = 0;

        while (!open.isEmpty() && expanded < MAX_NODES) {
            BlockPos current = open.poll().pos();
            if (!closed.add(current)) continue;
            expanded++;

            int cx = current.getX();
            int cy = current.getY();
            int cz = current.getZ();

            if (horizChebyshev(cx, cz, goalX, goalZ) <= 1) {
                return new PathResult(reconstruct(cameFrom, current, clearanceY, goal, true), true);
            }

            double h = octileHeuristic(cx, cz, goalX, goalZ);
            boolean currentIsRoad = isRoadAt(mapLookup, config, cx, cy, cz, hasRoadFilter);
            if (h < bestH - 1e-6 || (Math.abs(h - bestH) <= 1e-6 && currentIsRoad && !bestIsRoad)) {
                bestH = h;
                bestNode = current;
                bestIsRoad = currentIsRoad;
            }

            BlockPos parent = cameFrom.get(current);
            int prevDx = parent != null ? Integer.signum(cx - parent.getX()) : 0;
            int prevDz = parent != null ? Integer.signum(cz - parent.getZ()) : 0;
            double currentG = gScore.getOrDefault(current, Double.POSITIVE_INFINITY);

            for (int[] d : DIRS) {
                int dx = d[0];
                int dz = d[1];
                int nx = cx + dx;
                int nz = cz + dz;
                boolean diagonal = (dx != 0 && dz != 0);

                // Resolve floor elevation at neighbor (handles gentle 1-block ramps/slopes)
                int nextFloorY = resolveStepFloorY(nx, cy, nz, config, mapLookup, hasRoadFilter);
                BlockPos next = new BlockPos(nx, nextFloorY, nz);
                if (closed.contains(next)) continue;

                // Body-level obstacle check above the neighbor's resolved floor
                if (isSolidObstacle(mapLookup, nx, nextFloorY + 1, nz)
                        || isSolidObstacle(mapLookup, nx, nextFloorY + 2, nz)) {
                    continue;
                }

                MapEntry floorEntry = mapLookup.apply(next);
                boolean nextIsRoad = hasRoadFilter && floorEntry != null && config.isRoadBlock(floorEntry.blockId());

                // Prevent diagonal corner-cutting through solid walls or cutting off-road corners
                if (diagonal) {
                    if (isSolidObstacle(mapLookup, cx + dx, cy + 1, cz)
                            || isSolidObstacle(mapLookup, cx, cy + 1, cz + dz)) {
                        continue;
                    }
                    if (hasRoadFilter && nextIsRoad) {
                        boolean adjRoadA = hasNearbyRoadFloor(mapLookup, config, cx + dx, cy, cz);
                        boolean adjRoadB = hasNearbyRoadFloor(mapLookup, config, cx, cy, cz + dz);
                        if (!adjRoadA && !adjRoadB) {
                            continue;
                        }
                    }
                }

                double baseCost;
                if (hasRoadFilter) {
                    if (nextIsRoad) {
                        baseCost = COST_ROAD;
                    } else if (floorEntry != null) {
                        baseCost = COST_NON_ROAD_MAPPED;
                    } else {
                        baseCost = COST_UNMAPPED_WITH_ROADS;
                    }
                } else {
                    baseCost = (floorEntry != null) ? COST_MAPPED_NO_ROAD_FILTER : COST_UNMAPPED_NO_ROAD_FILTER;
                }

                double stepCost = baseCost * (diagonal ? SQRT2 : 1.0);

                // Prefer road centerline over road edges/curbs
                if (nextIsRoad) {
                    int nonRoadNeighbors = 0;
                    for (int[] c : CARDINALS) {
                        if (!hasNearbyRoadFloor(mapLookup, config, nx + c[0], nextFloorY, nz + c[1])) {
                            nonRoadNeighbors++;
                        }
                    }
                    stepCost += nonRoadNeighbors * PENALTY_ROAD_EDGE;
                }

                // Keep clearance away from known solid walls next to the path
                if (hasAdjacentWall(mapLookup, nx, nextFloorY + 1, nz)) {
                    stepCost += PENALTY_WALL_ADJACENT;
                }

                // Mild penalty for elevation changes and direction changes (smoother routes)
                if (nextFloorY != cy) {
                    stepCost += PENALTY_ELEVATION;
                }
                if (parent != null && (dx != prevDx || dz != prevDz)) {
                    stepCost += PENALTY_TURN;
                }

                double tentativeG = currentG + stepCost;
                if (tentativeG < gScore.getOrDefault(next, Double.POSITIVE_INFINITY)) {
                    cameFrom.put(next, current);
                    gScore.put(next, tentativeG);
                    double f = tentativeG + octileHeuristic(nx, nz, goalX, goalZ);
                    open.add(new Node(next, f));
                }
            }
        }

        if (!bestNode.equals(startNode)) {
            return new PathResult(reconstruct(cameFrom, bestNode, clearanceY, goal, false), false);
        }
        return new PathResult(List.of(goal.immutable()), false);
    }

    private static int resolveStartFloorY(
            BlockPos start,
            RouteConfig config,
            Function<BlockPos, @Nullable MapEntry> mapLookup,
            boolean hasRoadFilter
    ) {
        int sx = start.getX();
        int sy = start.getY();
        int sz = start.getZ();

        if (hasRoadFilter) {
            for (int dy : START_FLOOR_OFFSETS) {
                int y = sy + dy;
                MapEntry entry = mapLookup.apply(new BlockPos(sx, y, sz));
                if (entry != null && config.isRoadBlock(entry.blockId())) {
                    return y;
                }
            }
        }
        for (int dy : START_FLOOR_OFFSETS) {
            int y = sy + dy;
            MapEntry entry = mapLookup.apply(new BlockPos(sx, y, sz));
            if (entry != null && entry.solid()) {
                return y;
            }
        }
        return sy - 1;
    }

    private static int resolveStepFloorY(
            int x,
            int currentFloorY,
            int z,
            RouteConfig config,
            Function<BlockPos, @Nullable MapEntry> mapLookup,
            boolean hasRoadFilter
    ) {
        if (hasRoadFilter) {
            for (int dy : STEP_FLOOR_OFFSETS) {
                int y = currentFloorY + dy;
                MapEntry entry = mapLookup.apply(new BlockPos(x, y, z));
                if (entry != null && config.isRoadBlock(entry.blockId())) {
                    return y;
                }
            }
        }
        // Check flat floor first, then gentle step-down; only step up onto a non-road block
        // when the current level is explicitly mapped non-solid (otherwise an isolated solid
        // block at currentFloorY + 1 is likely a wall over unmapped ground).
        MapEntry sameLevel = mapLookup.apply(new BlockPos(x, currentFloorY, z));
        if (sameLevel != null && sameLevel.solid()) {
            return currentFloorY;
        }
        if (sameLevel != null) {
            MapEntry oneUp = mapLookup.apply(new BlockPos(x, currentFloorY + 1, z));
            if (oneUp != null && oneUp.solid()
                    && !isSolidObstacle(mapLookup, x, currentFloorY + 2, z)
                    && !isSolidObstacle(mapLookup, x, currentFloorY + 3, z)) {
                return currentFloorY + 1;
            }
        }
        MapEntry oneDown = mapLookup.apply(new BlockPos(x, currentFloorY - 1, z));
        if (oneDown != null && oneDown.solid()) {
            return currentFloorY - 1;
        }
        return currentFloorY;
    }

    private static boolean hasNearbyRoadFloor(
            Function<BlockPos, @Nullable MapEntry> mapLookup,
            RouteConfig config,
            int x,
            int refFloorY,
            int z
    ) {
        for (int dy : STEP_FLOOR_OFFSETS) {
            MapEntry entry = mapLookup.apply(new BlockPos(x, refFloorY + dy, z));
            if (entry != null && config.isRoadBlock(entry.blockId())) {
                return true;
            }
        }
        return false;
    }

    private static boolean isRoadAt(
            Function<BlockPos, @Nullable MapEntry> mapLookup,
            RouteConfig config,
            int x,
            int floorY,
            int z,
            boolean hasRoadFilter
    ) {
        if (!hasRoadFilter) return false;
        MapEntry entry = mapLookup.apply(new BlockPos(x, floorY, z));
        return entry != null && config.isRoadBlock(entry.blockId());
    }

    private static boolean isSolidObstacle(Function<BlockPos, @Nullable MapEntry> mapLookup, int x, int y, int z) {
        MapEntry entry = mapLookup.apply(new BlockPos(x, y, z));
        return entry != null && entry.solid();
    }

    private static boolean hasAdjacentWall(Function<BlockPos, @Nullable MapEntry> mapLookup, int x, int bodyY, int z) {
        for (int[] c : CARDINALS) {
            if (isSolidObstacle(mapLookup, x + c[0], bodyY, z + c[1])) {
                return true;
            }
        }
        return false;
    }

    private static int horizChebyshev(int ax, int az, int bx, int bz) {
        return Math.max(Math.abs(ax - bx), Math.abs(az - bz));
    }

    private static double octileHeuristic(int ax, int az, int bx, int bz) {
        int dx = Math.abs(ax - bx);
        int dz = Math.abs(az - bz);
        return (dx + dz) + (SQRT2 - 2.0) * Math.min(dx, dz);
    }

    private static List<BlockPos> reconstruct(
            Map<BlockPos, BlockPos> cameFrom,
            BlockPos end,
            int clearanceY,
            BlockPos finalGoal,
            boolean reachedGoal
    ) {
        List<BlockPos> path = new ArrayList<>();
        BlockPos cur = end;
        while (cameFrom.containsKey(cur)) {
            path.add(new BlockPos(cur.getX(), cur.getY() + clearanceY, cur.getZ()));
            cur = cameFrom.get(cur);
        }
        Collections.reverse(path);
        if (reachedGoal && (path.isEmpty() || !path.get(path.size() - 1).equals(finalGoal))) {
            path.add(finalGoal.immutable());
        }
        return path;
    }
}
