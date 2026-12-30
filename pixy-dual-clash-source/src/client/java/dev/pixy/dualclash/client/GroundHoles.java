package dev.pixy.dualclash.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;

/** Temporarily hides blocks in this client's copy of the world. The server world is never touched. */
final class GroundHoles {
    private record Hole(BlockState state, int[] ticks) {}
    private static final Map<BlockPos, Hole> HOLES = new HashMap<>();
    private static ClientLevel level;

    /** Removes the surface block under the point for the given time. */
    static void dig(ClientLevel world, Vec3 at, int ticks) {
        if (!ClientFight.config.brokenBlocks) return;
        if (level != world) HOLES.clear();
        level = world;
        BlockPos pos = BlockPos.containing(at.x, at.y - 0.5, at.z);
        var player = Minecraft.getInstance().player;
        if (player != null && player.position().distanceToSqr(Vec3.atCenterOf(pos)) < 4) return;
        BlockState state = world.getBlockState(pos);
        if (state.isAir() || state.hasBlockEntity() || state.getDestroySpeed(world, pos) < 0
                || !state.getFluidState().isEmpty() || world.getBlockState(pos.below()).isAir()) return;
        HOLES.put(pos.immutable(), new Hole(state, new int[]{ticks}));
        world.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
    }

    static void tick() {
        for (Iterator<Map.Entry<BlockPos, Hole>> it = HOLES.entrySet().iterator(); it.hasNext(); ) {
            var e = it.next();
            if (--e.getValue().ticks()[0] > 0) continue;
            put(e.getKey(), e.getValue().state());
            it.remove();
        }
    }

    static void restore() {
        HOLES.forEach((pos, hole) -> put(pos, hole.state()));
        HOLES.clear();
    }

    private static void put(BlockPos pos, BlockState state) {
        if (Minecraft.getInstance().level == level && level.getBlockState(pos).isAir())
            level.setBlock(pos, state, Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
    }
}
