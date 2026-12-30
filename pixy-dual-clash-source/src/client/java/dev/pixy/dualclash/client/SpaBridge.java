package dev.pixy.dualclash.client;

import dev.pixy.dualclash.timeline.Script;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.world.entity.Avatar;

import java.lang.reflect.Method;
import java.util.HashMap;
import java.util.Map;

/**
 * Drives SmoothPlayerAnimations through its SpaApi: we set x.pixy.* variables and our graph entries
 * (assets/spa_packs/spa/graph/player.json) pick its walk, run and idle clips or our jointed combat clips.
 * Reflection is used so the build does not need the other mod's jar.
 */
public final class SpaBridge {
    private static Method set, onRig;
    private static boolean failed;
    private static final Map<Integer, AbstractClientPlayer> DRIVEN = new HashMap<>();

    private static boolean ready() {
        if (failed) return false;
        if (set != null) return true;
        try {
            for (Method m : Class.forName("com.huaxiaosheng.spapacks.api.SpaApi").getMethods()) {
                if (m.getName().equals("set")) set = m;
                if (m.getName().equals("onBentRig")) onRig = m;
            }
            failed = set == null || onRig == null;
        } catch (Throwable e) {
            failed = true;
        }
        if (failed) org.slf4j.LoggerFactory.getLogger("pixydualclash").warn("SpaApi not found, using own poses");
        return !failed;
    }

    /** True when this fighter's limbs are animated by SmoothPlayerAnimations. */
    public static boolean drives(int id) { return DRIVEN.containsKey(id); }

    public static void update(Avatar entity, float partial) {
        if (!(entity instanceof AbstractClientPlayer player) || !ClientFight.isFighter(player.getId()) || !ready()) return;
        try {
            if (!ClientFight.config.useSmoothAnimations || !(boolean) onRig.invoke(null, player)) {
                DRIVEN.remove(player.getId());
                return;
            }
            boolean attacker = ClientFight.isAttacker(player.getId());
            double t = ClientFight.script(partial);
            float[] p = ClientFight.pose(attacker, t);
            int pose = ClientFight.plan().poseId(attacker, t);
            // Distance travelled drives the walk and run cycle, so the feet keep up with the ground
            double facing = (attacker ? 1 : -1) * Math.signum(Math.cos(Math.toRadians(p[Script.SPIN])) + 1e-6);
            double cycle = (p[Script.U] + p[Script.S]) * facing / (pose == 3 ? 5.612 : 4.317);
            set.invoke(null, player, "pixy.phase", (float) (cycle - Math.floor(cycle)));
            set.invoke(null, player, "pixy.pose", (float) pose);
            DRIVEN.put(player.getId(), player);
        } catch (Throwable e) {
            failed = true;
            DRIVEN.clear();
        }
    }

    /** Gives the players back to their normal animations. */
    static void release() {
        for (var player : DRIVEN.values()) {
            try {
                set.invoke(null, player, "pixy.pose", 0f);
            } catch (Throwable ignored) {
                failed = true;
            }
        }
        DRIVEN.clear();
    }
}
