package dev.pixy.dualclash.client;

import dev.pixy.dualclash.config.DualClashConfig;
import dev.pixy.dualclash.timeline.Script;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Avatar;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

/**
 * Runs the fight on this client only. The clock is the world's game time, so a replay of the
 * same world time shows the same frame of the choreography.
 */
public final class ClientFight {
    public static DualClashConfig config = new DualClashConfig();
    static String attackerName, defenderName;
    static Vec3 center;
    static String cameraMode;
    private static Take take;
    private static Script plan;
    private static int attackerId = -1, defenderId = -1;
    private static long lastGameTime, elapsed;
    private static boolean frozen;
    private static double lastScript;
    private static CameraType previousCamera;
    private static final int HOLD_TICKS = 60;

    static void reload() {
        config = DualClashConfig.load();
        cameraMode = null;
    }

    static boolean inReplay() {
        var server = Minecraft.getInstance().getSingleplayerServer();
        return server != null && server.getClass().getName().startsWith("com.moulberry.flashback");
    }

    /** Players, fake players and mannequins are all Avatars. */
    private static Avatar find(Minecraft mc, String name) {
        for (var p : mc.level.players())
            if (p.getScoreboardName().equalsIgnoreCase(name) && !(inReplay() && p == mc.player)) return p;
        for (Entity e : mc.level.entitiesForRendering())
            if (e instanceof Avatar a && a != mc.player && a.getName().getString().equalsIgnoreCase(name)) return a;
        return null;
    }

    static String start() {
        Minecraft mc = Minecraft.getInstance();
        if (take != null) return "A fight is already active. Use /dualclash stop or restart.";
        if (attackerName == null || defenderName == null) return "Set both an attacker and a defender first.";
        Avatar a = find(mc, attackerName), d = find(mc, defenderName);
        if (a == null) return attackerName + " is not loaded near you (must be a player-type entity).";
        if (d == null) return defenderName + " is not loaded near you (must be a player-type entity).";
        if (a == d) return "Attacker and defender must be different.";
        if (!a.isAlive() || !d.isAlive() || a.isSpectator() || d.isSpectator())
            return "Both must be alive and not in spectator mode.";
        Vec3 delta = d.position().subtract(a.position()).multiply(1, 0, 1);
        if (delta.length() < 0.5) return "Stand them apart so the fight has a direction.";
        Vec3 axis = delta.normalize();
        Vec3 mid = center != null ? center : a.position().add(d.position()).scale(0.5);
        double floor = Terrain.floorAt(mc.level, mid.x, mid.z, Math.max(a.getY(), d.getY()));
        mid = new Vec3(mid.x, Double.isNaN(floor) ? Math.min(a.getY(), d.getY()) : floor, mid.z);
        float half = config.stagingDistance / 2;
        Script planned = config.script();
        float max = planned.extentFront + 1;
        Terrain.Side back = Terrain.scan(mc.level, mid, axis.scale(-1), max);
        Terrain.Side front = Terrain.scan(mc.level, mid, axis, max);
        // Cramped along the fighters' own line (a room, a ledge): use the roomiest direction instead
        if (back.clear + front.clear < 16) {
            Vec3 original = axis;
            for (int deg = 15; deg < 360; deg += 15) {
                Vec3 dir = original.yRot((float) Math.toRadians(deg));
                Terrain.Side b2 = Terrain.scan(mc.level, mid, dir.scale(-1), max);
                Terrain.Side f2 = Terrain.scan(mc.level, mid, dir, max);
                if (b2.clear + f2.clear > back.clear + front.clear + 2) { axis = dir; back = b2; front = f2; }
            }
        }

        Take t = new Take();
        t.start = mc.level.getGameTime();
        t.back = back;
        t.front = front;
        t.x = mid.x;
        t.y = mid.y;
        t.z = mid.z;
        t.yaw = (float) Math.toDegrees(Math.atan2(-axis.x, axis.z));
        t.attacker = attackerName;
        t.defender = defenderName;
        t.config = config;
        Take.ALL.add(t);
        Take.save();
        begin(mc, t);
        attackerId = a.getId();
        defenderId = d.getId();
        return null;
    }

    private static void begin(Minecraft mc, Take t) {
        take = t;
        plan = t.script();
        lastGameTime = mc.level.getGameTime();
        elapsed = t.elapsed(lastGameTime);
        lastScript = plan.scriptAt(elapsed);
    }

    /** Ends the visuals without touching the saved take. */
    static void clear() {
        take = null;
        attackerId = defenderId = -1;
        releaseCamera();
        SpaBridge.release();
        EffectsDirector.clear();
        GroundCracks.clear();
    }

    static void stop() {
        Minecraft mc = Minecraft.getInstance();
        if (take != null && !inReplay() && mc.level != null) {
            take.end = mc.level.getGameTime();
            Take.save();
        }
        clear();
    }

    static String setPaused(boolean pause) {
        var level = Minecraft.getInstance().level;
        if (take == null || inReplay()) return inReplay() ? "Use Flashback's own pause in a replay." : "No fight is active.";
        if (pause && take.pausedAt < 0) take.pausedAt = level.getGameTime();
        else if (!pause && take.pausedAt >= 0) {
            take.pauses.add(new long[]{take.pausedAt, level.getGameTime()});
            take.pausedAt = -1;
        }
        Take.save();
        return null;
    }

    static String status() {
        String s = "Attacker: " + attackerName + " | Defender: " + defenderName + " | Camera: " + mode()
                + " | Distance: " + (int) config.stagingDistance + " | Saved takes: " + Take.ALL.size();
        if (take == null) return s + " | Idle";
        return s + " | Scene " + plan.sceneAt(script(0)) + " of 5" + (take.pausedAt >= 0 ? " (paused)" : "");
    }

    static String mode() {
        if (cameraMode != null) return cameraMode;
        return inReplay() ? "free" : config.cameraMode;
    }

    private static void releaseCamera() {
        if (previousCamera != null) Minecraft.getInstance().options.setCameraType(previousCamera);
        previousCamera = null;
    }

    static void tick(Minecraft mc) {
        if (mc.level == null || mc.isPaused()) return;
        long now = mc.level.getGameTime();
        if (take == null) {
            // In a replay, saved takes start by themselves at their recorded world time
            if (!inReplay()) return;
            for (Take t : Take.ALL) {
                long e = t.elapsed(now);
                if (now >= t.start && now < t.end && e < t.script().realLength() + 1200
                        && find(mc, t.attacker) != null && find(mc, t.defender) != null) begin(mc, t);
            }
            if (take == null) return;
        }
        if (inReplay() && (now < take.start || now >= take.end)) { clear(); return; }
        Avatar a = find(mc, take.attacker), d = find(mc, take.defender);
        if (a == null || d == null) { clear(); return; }
        attackerId = a.getId();
        defenderId = d.getId();

        frozen = now == lastGameTime || take.pausedAt >= 0;
        lastGameTime = now;
        elapsed = take.elapsed(now);
        double script = plan.scriptAt(elapsed);
        if (cameraActive()) {
            if (previousCamera == null) previousCamera = mc.options.getCameraType();
            mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
        } else {
            releaseCamera();
        }
        // Seeking: drop leftovers and do not fire every skipped event at once
        if (script < lastScript || script - lastScript > 40) {
            EffectsDirector.clear();
            GroundCracks.clear();
            lastScript = script;
        }
        EffectsDirector.tick(mc, lastScript, script, frozen);
        lastScript = script;
    }

    public static boolean active() { return take != null; }

    public static boolean cameraActive() {
        return take != null && "cinematic".equals(mode()) && elapsed < plan.realLength() + HOLD_TICKS;
    }

    private static float frame(float partial) { return frozen ? 0 : partial; }
    public static double script(float partial) { return plan.scriptAt(elapsed + frame(partial)); }
    public static double seconds(float partial) { return (elapsed + frame(partial)) / 20.0; }
    public static Script plan() { return plan; }
    public static float[] camera(double t) { return plan.camera(t); }
    public static float half() { return take.config.stagingDistance / 2; }

    public static boolean isFighter(int id) { return take != null && (id == attackerId || id == defenderId); }

    public static boolean localPlayerLocked() {
        var p = Minecraft.getInstance().player;
        return p != null && !inReplay() && isFighter(p.getId());
    }

    /** True while a fighter is deep enough underground that nothing should be drawn. */
    public static boolean underground(int id) {
        return isFighter(id) && pose(isAttacker(id), script(0))[Script.V] < -1.2f;
    }

    public static boolean isAttacker(int id) { return attackerId == id; }
    public static float yaw(boolean attacker) { return attacker ? take.yaw : take.yaw + 180; }

    public static float[] pose(boolean attacker, double t) {
        float[] out = new float[Script.CHANNELS];
        plan.sample(attacker, t, out);
        return out;
    }

    /** Arena coordinates to world space, fitted to the measured terrain. */
    public static Vec3 world(double u, double v, double w) {
        double f = fit(u);
        return raw(f, ground(f) + v, w);
    }

    private static double fit(double u) {
        float half = half();
        Terrain.Side side = u < 0 ? take.back : take.front;
        if (side == null) return u;
        return Terrain.fit(u, side.clear, u < 0 ? half + 0.5f : plan.extentFront);
    }

    private static float ground(double u) {
        Terrain.Side side = u < 0 ? take.back : take.front;
        return side == null ? 0 : Terrain.sample(side.floor, Math.abs(u), 0);
    }

    private static Vec3 raw(double u, double v, double w) {
        double r = Math.toRadians(take.yaw);
        double fx = -Math.sin(r), fz = Math.cos(r);
        return new Vec3(take.x + fx * u - fz * w, take.y + v, take.z + fz * u + fx * w);
    }

    public static Vec3 position(boolean attacker, double t) {
        float[] p = pose(attacker, t), o = pose(!attacker, t);
        double u = p[Script.U], mid = (u + o[Script.U]) / 2;
        // Fighters in contact are fitted as a pair, keeping their spacing and height
        double close = Math.max(0, Math.min(1, (3 - Math.abs(u - o[Script.U])) / 1.5));
        double f = fit(u) * (1 - close) + (fit(mid) + u - mid) * close;
        double height = ground(f) * (1 - close) + ground(fit(mid)) * close;
        double v = p[Script.V];
        Terrain.Side side = f < 0 ? take.back : take.front;
        if (v > 0 && side != null) v = Math.min(v, Math.max(0, Terrain.sample(side.head, Math.abs(f), 6) - 2));
        return raw(f, height + v, attacker ? p[Script.S] : -p[Script.S]);
    }
}
