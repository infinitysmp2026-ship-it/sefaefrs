package dev.pixy.dualclash.client;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;

/** Measures the ground along the fight line once, so the fight can follow hills, rooms and roofs. */
final class Terrain {
    static final float STEP = 0.5f;

    static final class Side {
        float clear;
        float[] floor, head;
    }

    /** Height of the walkable top near refY, or NaN if there is none. */
    static double floorAt(Level level, double x, double z, double refY) {
        for (int y = (int) Math.floor(refY + 1.25); y >= Math.floor(refY - 3.5); y--) {
            BlockPos p = BlockPos.containing(x, y, z);
            VoxelShape shape = level.getBlockState(p).getCollisionShape(level, p);
            if (shape.isEmpty()) continue;
            double top = y + shape.max(net.minecraft.core.Direction.Axis.Y);
            if (top <= refY + 1.25 && headroom(level, x, z, top) >= 1.8f) return top;
        }
        return Double.NaN;
    }

    private static float headroom(Level level, double x, double z, double floor) {
        for (int h = 0; h < 6; h++) {
            BlockPos p = BlockPos.containing(x, floor + h + 0.1, z);
            if (!level.getBlockState(p).getCollisionShape(level, p).isEmpty()) return h;
        }
        return 6;
    }

    /** Follows the ground outwards from the centre until a wall, cliff or max distance. */
    static Side scan(Level level, Vec3 centre, Vec3 dir, float max) {
        int n = (int) (max / STEP) + 1;
        Side s = new Side();
        s.floor = new float[n];
        s.head = new float[n];
        double y = centre.y;
        for (int i = 0; i < n; i++) {
            Vec3 p = centre.add(dir.scale(i * STEP));
            double top = floorAt(level, p.x, p.z, y);
            if (Double.isNaN(top)) {
                if (i == 0) top = centre.y;
                else {
                    s.floor = java.util.Arrays.copyOf(s.floor, i);
                    s.head = java.util.Arrays.copyOf(s.head, i);
                    break;
                }
            }
            y = top;
            s.floor[i] = (float) (top - centre.y);
            s.head[i] = headroom(level, p.x, p.z, top);
            s.clear = i * STEP;
        }
        return s;
    }

    static float sample(float[] values, double distance, float fallback) {
        if (values == null || values.length == 0) return fallback;
        double i = Math.max(0, Math.min(values.length - 1, distance / STEP));
        int a = (int) i, b = Math.min(values.length - 1, a + 1);
        return (float) (values[a] + (values[b] - values[a]) * (i - a));
    }

    /** Squeezes long movements into the clear space. Close contact near the centre is untouched. */
    static double fit(double u, float clear, float extent) {
        double d = Math.abs(u), limit = Math.max(1, clear - 0.3);
        if (limit >= extent) return u;
        double out = limit > 4 && d > 4 ? 4 + (d - 4) * (limit - 4) / (extent - 4) : Math.min(d, limit);
        return Math.copySign(out, u);
    }
}
