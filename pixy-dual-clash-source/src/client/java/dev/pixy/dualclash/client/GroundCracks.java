package dev.pixy.dualclash.client;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Random;

/** Vanilla crack overlays drawn only on this client. No blocks are changed. */
final class GroundCracks {
    private static final Map<BlockPos, Integer> CRACKS = new LinkedHashMap<>();
    private static ClientLevel level;

    static void impact(ClientLevel world, Vec3 at) {
        if (!ClientFight.config.groundCracks) return;
        if (level != world) CRACKS.clear();
        level = world;
        Random random = new Random(7);
        BlockPos centre = BlockPos.containing(at.x, at.y - 0.5, at.z);
        for (int ray = 0; ray < 6; ray++) {
            double angle = ray * Math.PI / 3 + random.nextDouble() * 0.5;
            for (int r = 0; r <= 5; r++) {
                BlockPos p = centre.offset((int) Math.round(Math.cos(angle) * r), 0,
                        (int) Math.round(Math.sin(angle) * r));
                if (!level.getBlockState(p).isAir()) CRACKS.putIfAbsent(p, Math.max(1, 9 - r));
            }
        }
        refresh();
    }

    static void refresh() {
        int id = -9000;
        for (var e : CRACKS.entrySet()) level.destroyBlockProgress(id--, e.getKey(), e.getValue());
    }

    static void clear() {
        int id = -9000;
        for (BlockPos p : CRACKS.keySet()) level.destroyBlockProgress(id--, p, -1);
        CRACKS.clear();
    }
}
