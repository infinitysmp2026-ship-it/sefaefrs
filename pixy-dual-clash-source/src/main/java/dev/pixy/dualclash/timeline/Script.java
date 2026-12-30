package dev.pixy.dualclash.timeline;

import java.util.ArrayList;
import java.util.List;

/**
 * The whole fight: poses, camera, effects and slow motion, in script ticks (20 per second).
 * u = blocks along the fight line (attacker starts negative), v = height, s = fighter's own right.
 */
public final class Script {
    public static final int U = 0, V = 1, S = 2, PITCH = 3, SPIN = 4, CROUCH = 5, TWIST = 6, HEAD = 7,
            RAX = 8, RAY = 9, RAZ = 10, LAX = 11, LAY = 12, LAZ = 13, RLX = 14, RLZ = 15, LLX = 16, LLZ = 17,
            STRIDE = 18, LOCO = 19;
    public static final int CHANNELS = 20;

    /** who: 0 attacker, 1 defender (position follows them), -1 fixed at u. */
    public record Ev(double t, String fx, int who, double u, double v) {}
    private record Key(double t, float[] v, int ease, int pose) {}
    private static final int SMOOTH = 0, STRIKE = 1, LINEAR = 2, OUT = 3;

    private static final float[] REST = {CROUCH, .12f, PITCH, 4, RAX, -48, RAY, -16, LAX, -62, LAY, 22, RLX, 14, RLZ, 6, LLX, -16, LLZ, -6, LOCO, 1};
    private static final float[] WALK = {PITCH, 4, RAX, -18, RAZ, 6, LAX, -18, LAZ, -6, STRIDE, 32, LOCO, 1};
    private static final float[] RUN = {PITCH, 28, HEAD, -20, RAX, -10, RAZ, 14, LAX, -10, LAZ, -14, STRIDE, 62, LOCO, 1};
    private static final float[] WINDUP = {PITCH, 14, TWIST, 35, RAX, 30, RAZ, 25, LAX, -80, LAY, 20, RLX, 35, LLX, -35};
    private static final float[] PUNCH = {PITCH, 16, TWIST, -28, RAX, -90, RAY, -5, LAX, 25, LAZ, -20, RLX, 38, LLX, -32};
    private static final float[] LPUNCH = {PITCH, 16, TWIST, 28, LAX, -72, LAY, 5, RAX, -70, RAY, -30, RLX, -30, LLX, 30};
    private static final float[] LOWPUNCH = {CROUCH, .8f, PITCH, 20, TWIST, -34, HEAD, -20, RAX, -82, LAX, 30, LAZ, -30, RLX, 48, LLX, -46};
    private static final float[] SLIDE = {CROUCH, .35f, PITCH, -22, HEAD, 15, RAX, -35, RAZ, 40, LAX, -35, LAZ, -40, RLX, -34, RLZ, 8, LLX, 24, LLZ, -8};
    private static final float[] KICK = {PITCH, -28, HEAD, 20, RAX, 25, RAZ, 45, LAX, -20, LAZ, -55, RLX, -105, LLX, 8};
    private static final float[] FLYKICK = {PITCH, -12, HEAD, 12, RAX, 20, RAZ, 55, LAX, -30, LAZ, -55, RLX, -52, LLX, 30};
    private static final float[] BLOCK1 = {CROUCH, .15f, PITCH, -4, RAX, -112, RAY, -30, LAX, 8, LAZ, -12, RLX, 18, LLX, -16};
    private static final float[] CATCH = {PITCH, -6, TWIST, -12, RAX, -84, RAY, -6, LAX, -20, LAZ, -30, RLX, 26, LLX, -22};
    private static final float[] TUCK = {PITCH, -8, RAX, -40, RAZ, 40, LAX, -40, LAZ, -40, RLX, -60, LLX, -35};
    private static final float[] AXE = {PITCH, -14, HEAD, 35, RAX, -60, RAZ, 60, LAX, -60, LAZ, -60, RLX, -12, LLX, -75};
    private static final float[] AIR = {HEAD, -15, RAX, -150, RAZ, 45, LAX, -140, LAZ, -45, RLX, -40, RLZ, 14, LLX, -15, LLZ, -14};
    private static final float[] HELD = {PITCH, -90, V, .4f, RAX, -170, RAZ, 30, LAX, -150, LAZ, -40, RLX, -4, LLX, 12, LLZ, -20};
    private static final float[] DOWN = {PITCH, -90, V, -.63f, RAX, -8, RAZ, 75, LAX, -4, LAZ, -55, RLZ, 10, LLZ, -16};
    private static final float[] DIVE = {PITCH, 25, V, -2.4f, RAX, -175, LAX, -175, LOCO, 0};
    private static final float[] VICTORY = {PITCH, -3, HEAD, 14, RAX, -150, RAZ, 10, LAX, -10, LAZ, -16, RLZ, 6, LLZ, -6};

    private final List<Key> a = new ArrayList<>(), d = new ArrayList<>(), cam = new ArrayList<>();
    private final List<Ev> events = new ArrayList<>();
    private final List<Double> slow = new ArrayList<>();
    private final int[] sceneStart = new int[5];
    private final double[] real;
    public final int end, overcastAt;
    public final float half, extentFront;

    public Script(float half, double minutes, double speed, double slowFactor, int slowTicks) {
        this.half = half;
        this.extentFront = half + 16;
        int length = build(0);
        double base = length + slow.size() * Math.max(0, slowFactor - 1) * slowTicks * 2 / Math.PI;
        int rest = (int) Math.max(40, (minutes * 1200 - base) / 4.5);
        end = build(rest);
        overcastAt = sceneStart[4];
        addSwings();
        real = new double[end + 1];
        for (int t = 0; t < end; t++) {
            double w = 1;
            for (double m : slow) {
                double x = (t - m + 2) / slowTicks;
                if (x > 0 && x < 1) w = Math.max(w, 1 + (slowFactor - 1) * Math.sin(Math.PI * x));
            }
            real[t + 1] = real[t] + w / Math.max(.25, speed);
        }
    }

    private void key(List<Key> track, double t, double u, float[] pose, int ease, float... extra) {
        float[] v = new float[CHANNELS];
        v[U] = (float) u;
        for (int i = 0; i < pose.length; i += 2) v[(int) pose[i]] = pose[i + 1];
        for (int i = 0; i < extra.length; i += 2) v[(int) extra[i]] = extra[i + 1];
        track.add(new Key(t, v, ease, id(pose)));
    }

    /** Animation number used by the SmoothPlayerAnimations graph. */
    private static int id(float[] pose) {
        float[][] all = {REST, WALK, RUN, WINDUP, PUNCH, LPUNCH, LOWPUNCH, SLIDE, KICK, FLYKICK, BLOCK1,
                CATCH, TUCK, AXE, AIR, HELD, DOWN, DIVE, VICTORY};
        for (int i = 0; i < all.length; i++) if (all[i] == pose) return i + 1;
        return 0;
    }

    public int poseId(boolean attacker, double t) {
        List<Key> track = attacker ? a : d;
        int i = segment(track, t);
        Key from = track.get(i - 1), to = track.get(i);
        // Long waits keep the old animation until shortly before the next move
        Key k = to.pose > 3 && to.t - from.t > 14 && t < to.t - 10 ? from : to;
        float[] now = new float[CHANNELS];
        blend(track, t, now);
        return k.pose == 1 && now[STRIDE] > 1 ? 2 : k.pose;
    }

    private void ev(double t, String fx, int who, double u, double v) { events.add(new Ev(t, fx, who, u, v)); }

    private float[] shot(double t, double focus, double du, double side, double height, double aim, double fov) {
        return new float[]{(float) t, (float) (focus + du), (float) side, (float) height, (float) focus, 0, (float) aim, (float) fov};
    }

    /** Hard cut to a new angle; glide() moves smoothly from the previous one. */
    private void cut(double t, double focus, double du, double side, double height, double aim, double fov) {
        if (!cam.isEmpty()) {
            float[] hold = cam.get(cam.size() - 1).v.clone();
            hold[0] = (float) (t - .01);
            cam.add(new Key(t - .01, hold, LINEAR, 0));
        }
        glide(t, focus, du, side, height, aim, fov);
    }

    private void glide(double t, double focus, double du, double side, double height, double aim, double fov) {
        cam.add(new Key(t, shot(t, focus, du, side, height, aim, fov), SMOOTH, 0));
    }

    /** Rest mode: both fighters circle slowly in a fighting stance while the camera changes angle. */
    private int rest(int t, int ticks, double ua, double ud) {
        if (ticks <= 0) return t;
        double mid = (ua + ud) / 2, r = (ud - ua) / 2;
        double swing = Math.toRadians(Math.min(45, 250 / Math.max(1, r)));
        double period = ticks / (double) Math.max(1, Math.round(ticks / 240.0));
        for (int i = 10; i <= ticks; i += 10) {
            double angle = i + 10 > ticks ? 0 : swing * Math.sin(2 * Math.PI * i / period);
            float spin = (float) Math.toDegrees(angle), side = (float) (r * Math.sin(angle));
            float stride = i + 10 > ticks ? 0 : 14;
            key(a, t + i, mid - r * Math.cos(angle), REST, LINEAR, S, side, SPIN, spin, STRIDE, stride);
            key(d, t + i, mid + r * Math.cos(angle), REST, LINEAR, S, side, SPIN, spin, STRIDE, stride);
        }
        double wide = 6 + r * 1.3;
        for (int i = 0, n = 0; i < ticks; i += 160, n++) {
            int next = Math.min(ticks, i + 160) - 1;
            switch (n % 4) {
                case 0 -> { cut(t + i, mid, 0, wide, 2.4, 1, 68); glide(t + next, mid, 2, wide * .9, 2, 1, 64); }
                case 1 -> { cut(t + i, mid - r, -2.5, 2.2, 1.9, 1.4, 55); glide(t + next, mid - r, -2, 3, 1.7, 1.4, 52); }
                case 2 -> { cut(t + i, mid, -r - 3, 3, .5, 1.3, 65); glide(t + next, mid, -r - 2, 5, .8, 1.2, 62); }
                default -> { cut(t + i, mid + r, 2.5, 2.2, 1.9, 1.4, 55); glide(t + next, mid + r, 2, 3, 1.7, 1.4, 52); }
            }
        }
        return t + ticks;
    }

    private void slide(int t, double fromA, double toA, double fromD, double toD) {
        key(a, t, fromA, SLIDE, SMOOTH);
        key(d, t, fromD, SLIDE, SMOOTH);
        key(a, t + 30, toA, SLIDE, OUT);
        key(d, t + 30, toD, SLIDE, OUT);
        for (int i = 2; i < 30; i += 3) {
            ev(t + i, "trail", 0, 0, 0);
            ev(t + i, "trail", 1, 0, 0);
        }
        key(a, t + 46, toA, REST, SMOOTH);
        key(d, t + 46, toD, REST, SMOOTH);
    }

    private int build(int rest) {
        a.clear(); d.clear(); cam.clear(); events.clear(); slow.clear();
        double h = half;
        int t = 0;
        key(a, 0, -h, REST, SMOOTH);
        key(d, 0, h, REST, SMOOTH);
        cut(0, 0, 0, h * 1.5, 4, 1, 70);
        glide(50, 0, 0, h * 1.3, 3, 1, 68);
        t = rest(50, rest / 2, -h, h);

        // Scene 1: walk, run, punch, slide apart
        sceneStart[0] = 0;
        int walk = (int) (h / 2 * 11), run = (int) ((h / 2 - 3) * 3.6) + 6;
        key(a, t + 10, -h, WALK, SMOOTH);
        key(d, t + 10, h, WALK, SMOOTH);
        key(a, t + 10 + walk, -h / 2, WALK, LINEAR);
        key(d, t + 10 + walk, h / 2, WALK, LINEAR);
        cut(t + 10, -h / 2, 0, 7, 1.6, 1.2, 62);
        glide(t + 10 + walk, -h / 4, 0, 7, 1.5, 1.2, 60);
        t += 10 + walk;
        key(a, t + 8, -h / 2 + 1, RUN, SMOOTH);
        key(d, t + 8, h / 2 - 1, RUN, SMOOTH);
        key(a, t + run, -3, RUN, LINEAR);
        key(d, t + run, 3, RUN, LINEAR);
        for (int i = 8; i < run; i += 3) { ev(t + i, "trail", 0, 0, 0); ev(t + i, "trail", 1, 0, 0); }
        cut(t, 0, -h / 2, 4.5, 1, 1.2, 65);
        t += run;
        key(a, t + 6, -1.3, WINDUP, SMOOTH, S, -.3f);
        key(d, t + 6, 1.3, WINDUP, SMOOTH, S, -.3f);
        key(a, t + 12, -.7, PUNCH, STRIKE, S, -.3f);
        key(d, t + 12, .7, PUNCH, STRIKE, S, -.3f);
        key(a, t + 22, -.7, PUNCH, SMOOTH, S, -.3f);
        key(d, t + 22, .7, PUNCH, SMOOTH, S, -.3f);
        cut(t, 0, .2, 2.8, 1.5, 1.35, 48);
        ev(t + 2, "whoosh", -1, 0, 1.4);
        ev(t + 12, "punch", -1, 0, 1.4);
        slow.add(t + 12.0);
        slide(t + 22, -.7, -6, .7, 6);
        cut(t + 24, 0, 0, 13, 3, 1, 68);
        t += 68;
        t = rest(t, rest, -6, 6);

        // Scene 2: challenge, run, double kick, slide apart
        sceneStart[1] = t;
        cut(t, -6, -2.5, 3, 1.8, 1.4, 50);
        key(a, t + 8, -6, REST, SMOOTH, RAX, -88, RAY, 0);
        for (int i = 0; i < 3; i++) {
            key(a, t + 16 + i * 12, -6, REST, SMOOTH, RAX, -128, RAY, 0, HEAD, 6);
            key(a, t + 22 + i * 12, -6, REST, SMOOTH, RAX, -86, RAY, 0);
        }
        key(d, t + 48, 6, REST, SMOOTH);
        t += 52;
        key(a, t, -6, REST, SMOOTH);
        key(d, t, 6, REST, SMOOTH);
        key(a, t + 8, -5, RUN, SMOOTH);
        key(d, t + 8, 5, RUN, SMOOTH);
        key(a, t + 24, -1.6, RUN, LINEAR);
        key(d, t + 24, 1.6, RUN, LINEAR);
        cut(t + 4, 0, 0, 8, 1.3, 1, 65);
        key(a, t + 34, -.7, KICK, STRIKE, S, -.12f);
        key(d, t + 34, .7, KICK, STRIKE, S, -.12f);
        key(a, t + 44, -.7, KICK, SMOOTH, S, -.12f);
        key(d, t + 44, .7, KICK, SMOOTH, S, -.12f);
        glide(t + 32, 0, 0, 3.4, 1, 1, 52);
        ev(t + 34, "kick", -1, 0, 1);
        slow.add(t + 34.0);
        slide(t + 44, -.7, -6, .7, 6);
        cut(t + 46, 0, -2, 12, 2.6, 1, 68);
        t += 90;
        t = rest(t, rest, -6, 6);

        // Scene 3: underground ambush, one-hand block, torso punch, launch, air kick, slam
        sceneStart[2] = t;
        cut(t, 6, -1, 4, .35, .9, 62);
        key(a, t, -6, REST, SMOOTH);
        key(d, t, 6, REST, SMOOTH);
        key(d, t + 14, 6, REST, SMOOTH, CROUCH, .7f, PITCH, 22, LOCO, 0);
        key(d, t + 21, 5.6, TUCK, SMOOTH, V, .9f, PITCH, 70);
        key(d, t + 29, 5.2, DIVE, STRIKE, PITCH, 150);
        ev(t + 25, "burst", -1, 5.3, 0);
        key(d, t + 82, -7.2, DIVE, SMOOTH);
        for (int i = 32; i < 82; i += 4) ev(t + i, "tunnel", -1, 5.2 - 12.4 * (i - 29) / 53.0, 0);
        cut(t + 34, 0, 0, 10, 1.2, .2, 66);
        glide(t + 80, -6.5, 0, 4.5, .4, .6, 62);
        key(a, t + 84, -6, REST, SMOOTH);
        key(d, t + 82.5, -7.2, DIVE, LINEAR, SPIN, 180);
        key(d, t + 89, -7.25, TUCK, OUT, SPIN, 180, V, .9f);
        key(d, t + 95, -7.2, WINDUP, STRIKE, SPIN, 180);
        ev(t + 84, "emerge", -1, -7.2, 0);
        slow.add(t + 86.0);
        cut(t + 84, -6.6, -3.5, 3.5, .7, 1.2, 64);
        key(a, t + 102, -6, BLOCK1, STRIKE, SPIN, 180);
        key(d, t + 102, -7.15, PUNCH, STRIKE, SPIN, 180);
        ev(t + 102, "block", -1, -6.6, 1.45);
        slow.add(t + 102.0);
        cut(t + 98, -6.6, 0, 3, 1.6, 1.3, 46);
        key(a, t + 112, -6.05, BLOCK1, SMOOTH, SPIN, 180);
        key(d, t + 112, -7.15, PUNCH, SMOOTH, SPIN, 180);
        key(a, t + 122, -6.3, LPUNCH, STRIKE, SPIN, 180);
        key(d, t + 122, -7.2, PUNCH, SMOOTH, SPIN, 180, PITCH, -12);
        ev(t + 122, "torso", -1, -6.8, 1.05);
        slow.add(t + 122.0);
        key(a, t + 132, -6.3, LPUNCH, SMOOTH, SPIN, 180);
        key(d, t + 150, -7.4, AIR, OUT, SPIN, 180, V, 7, PITCH, -35);
        cut(t + 126, -7, 1.5, 5, .35, 4.5, 75);
        key(a, t + 150, -6.3, REST, SMOOTH, SPIN, 180);
        key(a, t + 150.01, -7.55, TUCK, LINEAR, SPIN, 180, V, 9.6f);
        ev(t + 150, "poof", -1, -6.3, 1);
        ev(t + 151, "poof", -1, -7.55, 10);
        key(a, t + 160, -7.55, TUCK, SMOOTH, SPIN, 180, V, 9.6f);
        key(a, t + 170, -7.5, AXE, STRIKE, SPIN, 180, V, 8.5f);
        key(d, t + 170, -7.4, AIR, SMOOTH, SPIN, 180, V, 7, PITCH, -65);
        cut(t + 154, -7.4, .2, 2.5, 13, 7.5, 62);
        ev(t + 170, "kick", -1, -7.45, 8.6);
        slow.add(t + 170.0);
        key(d, t + 184, -7.4, DOWN, STRIKE, SPIN, 180);
        key(a, t + 184, -7.3, AXE, STRIKE, SPIN, 180, V, 3);
        cut(t + 176, -7.4, 3, 11, 4, 1.5, 70);
        ev(t + 184, "slam", -1, -7.4, 0);
        slow.add(t + 184.0);
        key(a, t + 204, -6.4, REST, SMOOTH, SPIN, 180);
        key(d, t + 236, -7.4, DOWN, SMOOTH, SPIN, 180);
        // Defender returns to the stored starting mark; the attacker stays
        key(d, t + 236.01, h, REST, LINEAR, CROUCH, .8f);
        ev(t + 236, "poof", -1, -7.4, .5);
        ev(t + 238, "poof", -1, h, 1);
        key(d, t + 266, h, REST, SMOOTH);
        cut(t + 236, h, -4, 3.5, 1.8, 1.2, 58);
        t += 268;

        // Scene 4: turn, rush punch, leg catch, spinning throw
        sceneStart[3] = t;
        cut(t, -6.4, -2.5, 3, 1.8, 1.5, 48);
        key(a, t, -6.4, REST, SMOOTH, SPIN, 180);
        key(a, t + 20, -6.4, REST, SMOOTH, HEAD, 8);
        key(d, t + 20, h, REST, SMOOTH);
        t += 24;
        t = rest(t, rest, -6.4, h);
        key(a, t, -6.4, REST, SMOOTH);
        key(d, t, h, REST, SMOOTH);
        int rush = (int) ((h + 4) * 3.2) + 8;
        key(a, t + 8, -5, RUN, SMOOTH);
        key(a, t + rush, h - 2.2, RUN, LINEAR);
        cut(t + 2, 0, -3, 8, 1.4, 1.2, 66);
        glide(t + rush, h - 1, -1, 4, 1.4, 1.3, 55);
        for (int i = 8; i < rush; i += 3) ev(t + i, "trail", 0, 0, 0);
        t += rush;
        key(a, t + 4, h - 1.6, WINDUP, SMOOTH);
        key(a, t + 10, h - 1.05, PUNCH, STRIKE);
        key(d, t + 10, h, REST, SMOOTH);
        ev(t + 10, "punch", -1, h - .4, 1.4);
        key(d, t + 14, h + .5, SLIDE, OUT);
        key(d, t + 34, h + 3, SLIDE, OUT);
        key(a, t + 20, h - 1.05, PUNCH, SMOOTH);
        for (int i = 14; i < 34; i += 3) ev(t + i, "trail", 1, 0, 0);
        key(a, t + 36, h - 2.5, REST, SMOOTH);
        key(d, t + 46, h + 3, REST, SMOOTH);
        key(a, t + 56, h - .2, RUN, SMOOTH);
        key(a, t + 64, h + .8, TUCK, LINEAR, V, 1);
        key(a, t + 72, h + 1.8, FLYKICK, STRIKE, V, .9f, S, -.1f);
        key(d, t + 72, h + 3, CATCH, STRIKE);
        cut(t + 58, h + 2.4, 0, 3, 1.3, 1.2, 50);
        ev(t + 60, "whoosh", 0, 0, 1);
        ev(t + 72, "catch", -1, h + 2.4, 1.3);
        slow.add(t + 72.0);
        key(a, t + 90, h + 1.8, FLYKICK, SMOOTH, V, .8f, S, -.1f);
        key(d, t + 90, h + 3, CATCH, SMOOTH);
        cut(t + 92, h + 3, 0, 6, 3.4, 1, 62);
        double centre = h + 3, r = 1.4;
        for (int i = 4; i <= 40; i += 4) {
            double x = i / 40.0, angle = 2 * Math.PI * x * x;
            float spin = (float) (360 * x * x);
            key(a, t + 90 + i, centre - r * Math.cos(angle), HELD, LINEAR, S, (float) (r * Math.sin(angle)), SPIN, spin);
            key(d, t + 90 + i, centre, CATCH, LINEAR, SPIN, spin);
        }
        ev(t + 94, "throw", -1, centre, 1.2);
        glide(t + 130, centre, -2, 6, 2.2, 1.2, 62);
        slow.add(t + 130.0);
        key(a, t + 148, h - 3, AIR, LINEAR, SPIN, 360, V, 2.6f, PITCH, -200);
        key(a, t + 166, h - 9, SLIDE, LINEAR, SPIN, 360, PITCH, -360);
        key(a, t + 166.01, h - 9, SLIDE, LINEAR);
        cut(t + 134, h - 4, 0, 13, 3, 1.5, 68);
        ev(t + 166, "land", 0, 0, 0);
        key(d, t + 146, centre, CATCH, SMOOTH, SPIN, 360);
        key(d, t + 146.01, centre, CATCH, LINEAR);
        key(a, t + 196, h - 9, REST, SMOOTH);
        key(d, t + 196, centre, REST, SMOOTH);
        t += 200;
        t = rest(t, rest, h - 9, centre);

        // Scene 5: low punch finisher and landing
        sceneStart[4] = t;
        key(a, t, h - 9, REST, SMOOTH);
        key(d, t, centre, REST, SMOOTH);
        cut(t, h - 9, -3, 2.5, .5, 1.3, 60);
        key(a, t + 20, h - 9, REST, SMOOTH, CROUCH, .4f);
        key(a, t + 28, h - 8, RUN, SMOOTH);
        key(a, t + 56, centre - 2.6, RUN, LINEAR);
        cut(t + 26, h - 5, -2, 4, .4, 1, 66);
        glide(t + 56, centre - 2, -1.5, 3.2, .5, 1, 58);
        for (int i = 28; i < 62; i += 2) ev(t + i, "trail", 0, 0, 0);
        key(a, t + 62, centre - 1.6, WINDUP, SMOOTH, CROUCH, .9f);
        key(a, t + 70, centre - .95, LOWPUNCH, STRIKE);
        key(d, t + 70, centre, REST, SMOOTH);
        ev(t + 70, "final", -1, centre - .35, 1.05);
        slow.add(t + 70.0);
        glide(t + 70, centre - .4, 0, 2.6, .8, 1.1, 44);
        key(a, t + 84, centre - .95, LOWPUNCH, SMOOTH);
        key(d, t + 82, centre + 3, AIR, LINEAR, V, 1.6f, PITCH, -90);
        key(d, t + 96, centre + 7, AIR, LINEAR, V, 2.4f, PITCH, -250);
        key(d, t + 110, centre + 10.5, AIR, LINEAR, V, 1.2f, PITCH, -380);
        key(d, t + 118, centre + 12, DOWN, STRIKE, PITCH, -450);
        cut(t + 76, centre + 6, -2, 13, 2.8, 1.4, 70);
        ev(t + 118, "crash", 1, 0, 0);
        slow.add(t + 118.0);
        cut(t + 112, centre + 11, -3, 4, 1.4, .5, 52);
        key(a, t + 150, centre - .5, REST, SMOOTH);
        key(d, t + 150, centre + 12.6, DOWN, SMOOTH, PITCH, -450);
        key(a, t + 180, centre - .5, VICTORY, SMOOTH);
        cut(t + 150, centre + 4, -10, 5, 3, 1, 66);
        glide(t + 340, centre + 4, -13, 8, 4.5, 1, 68);
        key(a, t + 340, centre - .5, VICTORY, SMOOTH);
        key(d, t + 340, centre + 12.6, DOWN, SMOOTH, PITCH, -450);
        return t + 340;
    }

    private void addSwings() {
        for (Ev e : new ArrayList<>(events))
            if (e.fx.matches("punch|kick|block|torso|final"))
                events.add(new Ev(e.t - (e.fx.equals("final") ? 9 : 4), e.fx.equals("final") ? "charge" : "swing", -1, e.u, e.v));
    }

    private static int segment(List<Key> keys, double t) {
        int lo = 0, hi = keys.size() - 1;
        while (hi - lo > 1) {
            int mid = (lo + hi) / 2;
            if (keys.get(mid).t < t) lo = mid; else hi = mid;
        }
        return hi;
    }

    private static void blend(List<Key> keys, double t, float[] out) {
        int i = segment(keys, t);
        Key from = keys.get(i - 1), to = keys.get(i);
        double x = Math.max(0, Math.min(1, (t - from.t) / Math.max(1e-6, to.t - from.t)));
        double e = switch (to.ease) {
            case STRIKE -> x * x * x;
            case LINEAR -> x;
            case OUT -> 1 - (1 - x) * (1 - x);
            default -> x * x * (3 - 2 * x);
        };
        for (int c = 0; c < out.length; c++) out[c] = (float) (from.v[c] + (to.v[c] - from.v[c]) * e);
    }

    public void sample(boolean attacker, double t, float[] out) {
        List<Key> track = attacker ? a : d;
        blend(track, t, out);
        if (out[LOCO] > .5f) {
            // Ease changes of speed (walk to run, stopping), but never across a teleport
            float[] before = new float[CHANNELS], after = new float[CHANNELS];
            blend(track, t - 3, before);
            blend(track, t + 3, after);
            if (out[STRIDE] > 1 && Math.abs(after[U] - before[U]) < 3) out[U] = (before[U] + 2 * out[U] + after[U]) / 4;
            // Overlapping action: arms and head trail the legs and torso slightly
            float[] lag = new float[CHANNELS];
            blend(track, t - 2.5, lag);
            for (int c : new int[]{HEAD, RAX, RAY, RAZ, LAX, LAY, LAZ}) out[c] = lag[c];
            // Fighting stance: weight shift, breathing, guard and head movement
            if (out[STRIDE] < 1 && out[CROUCH] < .2f) {
                double phase = t * .11 + (attacker ? 0 : 2.1);
                out[CROUCH] += .045f * (float) Math.sin(phase);
                out[S] += .04f * (float) Math.sin(phase * .5);
                out[TWIST] += 4f * (float) Math.sin(phase * .5);
                out[RAX] += 5f * (float) Math.sin(phase + .7);
                out[LAX] += 4f * (float) Math.sin(phase);
                out[HEAD] += 2.5f * (float) Math.sin(phase * .7);
                // Small foot shuffle and a looser guard
                out[RLX] += 4f * (float) Math.sin(phase * .5);
                out[LLX] -= 4f * (float) Math.sin(phase * .5);
                out[RAZ] += 3f * (float) Math.sin(phase * .8);
                out[LAZ] -= 3f * (float) Math.sin(phase * .8 + 1);
            }
        }
        // Legs swing with distance travelled, so feet match the ground speed
        if (out[STRIDE] > 0) {
            float swing = out[STRIDE] * (float) Math.sin((out[U] + out[S]) * 2.4);
            out[RLX] += swing;
            out[LLX] -= swing;
            out[RAX] -= swing * .6f;
            out[LAX] += swing * .6f;
        }
    }

    /** {t, camU, camSide, camHeight, targetU, targetSide, targetHeight, fov} */
    public float[] camera(double t) {
        float[] out = new float[8];
        blend(cam, t, out);
        return out;
    }

    public List<Ev> events() { return events; }
    public double realLength() { return real[end]; }

    public double scriptAt(double r) {
        if (r <= 0) return 0;
        if (r >= real[end]) return end;
        int lo = 0, hi = end;
        while (hi - lo > 1) {
            int mid = (lo + hi) / 2;
            if (real[mid] <= r) lo = mid; else hi = mid;
        }
        return lo + (r - real[lo]) / (real[hi] - real[lo]);
    }

    public int sceneAt(double t) {
        int s = 0;
        while (s < 4 && t >= sceneStart[s + 1]) s++;
        return s + 1;
    }
}
