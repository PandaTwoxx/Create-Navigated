package com.panda.createnavigated.route.nav;

import net.minecraft.core.BlockPos;

import java.util.ArrayList;
import java.util.List;

/**
 * Computes sampled parabolic ballistic trajectories for 3D routes:
 * y(t) = lerp(startY, targetY, t) + 4 * arcHeight * t * (1 - t)
 */
public final class BallisticArc {

    private BallisticArc() {}

    public static List<BlockPos> sample(BlockPos start, BlockPos target, int cruisingAltitude, int segments) {
        int steps = Math.max(4, Math.min(32, segments));
        double horizDist = Math.hypot(target.getX() - start.getX(), target.getZ() - start.getZ());
        double peakBase = Math.max(Math.max(start.getY(), target.getY()), cruisingAltitude);
        double midBase = 0.5 * (start.getY() + target.getY());
        double minArc = Math.min(8.0, Math.max(1.0, horizDist * 0.35));
        double arcHeight = Math.max(minArc, (peakBase + minArc * 0.75) - midBase);

        List<BlockPos> points = new ArrayList<>(steps);
        for (int i = 1; i <= steps; i++) {
            double t = (double) i / steps;
            double x = lerp(start.getX(), target.getX(), t);
            double z = lerp(start.getZ(), target.getZ(), t);
            double y = lerp(start.getY(), target.getY(), t) + 4.0 * arcHeight * t * (1.0 - t);
            points.add(BlockPos.containing(x, y, z));
        }
        return points;
    }

    private static double lerp(double a, double b, double t) {
        return a + (b - a) * t;
    }
}
