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
 * Bounded 2D / road-following A* pathfinder querying known map entries from
 * the controller's Storage Disk and Route Network shared map.
 * Capped at MAX_NODES expansions per call so it never stalls server ticks.
 */
public final class RoutePathfinder {

    public static final int MAX_NODES = 256;
    private static final int[][] DIRS = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}};

    private RoutePathfinder() {}

    private record Node(BlockPos pos, double fScore) {}

    public static List<BlockPos> find2DPath(
            BlockPos start,
            BlockPos goal,
            RouteConfig config,
            Function<BlockPos, @Nullable MapEntry> mapLookup
    ) {
        BlockPos flatStart = new BlockPos(start.getX(), start.getY(), start.getZ());
        BlockPos flatGoal = new BlockPos(goal.getX(), start.getY(), goal.getZ());

        if (flatStart.distManhattan(flatGoal) <= 1) {
            return List.of(goal.immutable());
        }

        PriorityQueue<Node> open = new PriorityQueue<>(Comparator.comparingDouble(Node::fScore));
        Map<BlockPos, BlockPos> cameFrom = new HashMap<>();
        Map<BlockPos, Double> gScore = new HashMap<>();
        Set<BlockPos> closed = new HashSet<>();

        gScore.put(flatStart, 0.0);
        open.add(new Node(flatStart, heuristic(flatStart, flatGoal)));

        BlockPos bestNode = flatStart;
        double bestH = heuristic(flatStart, flatGoal);
        int expanded = 0;

        while (!open.isEmpty() && expanded < MAX_NODES) {
            BlockPos current = open.poll().pos();
            if (!closed.add(current)) continue;
            expanded++;

            if (current.distManhattan(flatGoal) <= 1) {
                return reconstruct(cameFrom, current, goal);
            }

            double h = heuristic(current, flatGoal);
            if (h < bestH) {
                bestH = h;
                bestNode = current;
            }

            for (int[] d : DIRS) {
                BlockPos next = current.offset(d[0], 0, d[1]);
                if (closed.contains(next)) continue;

                MapEntry bodyEntry = mapLookup.apply(next);
                if (bodyEntry != null && bodyEntry.solid()) {
                    // Known solid wall/obstacle at vehicle level
                    continue;
                }

                // Check block directly underneath for road preference
                MapEntry floorEntry = mapLookup.apply(next.below());
                double stepCost;
                if (floorEntry != null && config.isRoadBlock(floorEntry.blockId())) {
                    stepCost = 0.35; // Strongly prefer mapped road blocks
                } else if (floorEntry != null) {
                    stepCost = 1.0;
                } else {
                    stepCost = 2.0;  // Mild penalty for unmapped tiles when roads are known
                }

                double tentativeG = gScore.getOrDefault(current, Double.POSITIVE_INFINITY) + stepCost;
                if (tentativeG < gScore.getOrDefault(next, Double.POSITIVE_INFINITY)) {
                    cameFrom.put(next, current);
                    gScore.put(next, tentativeG);
                    open.add(new Node(next, tentativeG + heuristic(next, flatGoal)));
                }
            }
        }

        // Return partial path toward closest reachable node if node cap hit
        if (!bestNode.equals(flatStart)) {
            return reconstruct(cameFrom, bestNode, goal);
        }
        return List.of(goal.immutable());
    }

    private static double heuristic(BlockPos a, BlockPos b) {
        return Math.abs(a.getX() - b.getX()) + Math.abs(a.getZ() - b.getZ());
    }

    private static List<BlockPos> reconstruct(Map<BlockPos, BlockPos> cameFrom, BlockPos end, BlockPos finalGoal) {
        List<BlockPos> path = new ArrayList<>();
        BlockPos cur = end;
        while (cameFrom.containsKey(cur)) {
            path.add(cur);
            cur = cameFrom.get(cur);
        }
        Collections.reverse(path);
        if (path.isEmpty() || path.get(path.size() - 1).distManhattan(finalGoal) > 1) {
            path.add(finalGoal.immutable());
        }
        return path;
    }
}
