package dev.pixy.dualclash.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ColorParticleOption;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

public final class EffectsDirector {
    private static final class Ring {
        Vec3 centre; boolean ground; float size; int age;
        Ring(Vec3 c, boolean g, float s) { centre = c; ground = g; size = s; }
    }

    private static final List<Ring> RINGS = new ArrayList<>();
    private static final Random RANDOM = new Random();
    public static float flash, shake;

    static void clear() { RINGS.clear(); flash = shake = 0; GroundHoles.restore(); }

    static void tick(Minecraft mc, double from, double to, boolean frozen) {
        ClientLevel level = mc.level;
        if (frozen) return;
        flash *= 0.6f;
        shake *= 0.78f;
        GroundHoles.tick();
        var plan = ClientFight.plan();
        for (var e : plan.events())
            if (crossed(from, to, e.t()))
                fire(level, e.fx(), e.who() < 0 ? ClientFight.world(e.u(), e.v(), 0)
                        : ClientFight.position(e.who() == 0, e.t()).add(0, e.v(), 0), e.who());
        // Cloud deck high above the arena. Particles only: light, time and colours stay untouched
        if (ClientFight.config.overcast && to >= plan.overcastAt) {
            int amount = to < plan.overcastAt + 60 ? 3 : 7;
            for (int i = 0; i < amount; i++) {
                Vec3 p = ClientFight.world((RANDOM.nextDouble() - .5) * 90, 24 + RANDOM.nextDouble() * 3,
                        (RANDOM.nextDouble() - .5) * 90);
                level.addAlwaysVisibleParticle(ParticleTypes.CAMPFIRE_SIGNAL_SMOKE, true, p.x, p.y, p.z, .01, 0, .004);
            }
        }

        float maxRadius = ClientFight.config.shockwaveRadius;
        RINGS.removeIf(r -> {
            r.age++;
            double radius = maxRadius * r.size * (1 - Math.pow(1 - r.age / 10.0, 2));
            int n = Math.round((24 + r.age * 3) * ClientFight.config.particleIntensity);
            for (int i = 0; i < n; i++) {
                double a = Math.PI * 2 * i / n, c = Math.cos(a), sin = Math.sin(a);
                Vec3 flat = new Vec3(c, 0, sin);
                if (r.ground) {
                    Vec3 p = r.centre.add(flat.scale(radius));
                    if (i % 2 == 0) spawn(level, ParticleTypes.DUST_PLUME, p, flat.scale(.12));
                    if (i % 3 == 0) {
                        BlockState under = level.getBlockState(BlockPos.containing(p.x, p.y - .5, p.z));
                        if (!under.isAir())
                            spawn(level, new BlockParticleOption(ParticleTypes.BLOCK, under), p, flat.scale(.5).add(0, .7, 0));
                    }
                } else {
                    // Two crossed rings read as a sphere from any camera angle
                    Vec3 upright = ClientFight.world(0, sin, c).subtract(ClientFight.world(0, 0, 0));
                    spawn(level, ParticleTypes.WHITE_SMOKE, r.centre.add(upright.scale(radius)), upright.scale(.14));
                    if (i % 3 == 0) spawn(level, ParticleTypes.WHITE_SMOKE, r.centre.add(flat.scale(radius)), flat.scale(.1));
                }
            }
            return r.age >= 10;
        });
    }

    private static boolean crossed(double from, double to, double t) { return from < t && to >= t; }

    private static void fire(ClientLevel level, String fx, Vec3 p, int who) {
        switch (fx) {
            case "trail" -> dust(level, p, 3);
            case "tunnel" -> {
                dust(level, p, 7);
                for (int i = 0; i < 4; i++) spawn(level, ParticleTypes.DUST_PLUME, p.add(random(1.2).multiply(1, 0, 1)), random(.1).add(0, .08, 0));
                if (RANDOM.nextInt(3) == 0) sound(level, p, "rumble", 2, 1f);
            }
            case "whoosh" -> sound(level, p, "air_whoosh", 2, 1f);
            case "swing" -> sound(level, p, "air_whoosh", 2, 1.25f);
            case "charge" -> sound(level, p, "anticipation", 3, 1f);
            case "poof" -> {
                for (int i = 0; i < 18 * ClientFight.config.particleIntensity; i++)
                    spawn(level, ParticleTypes.WHITE_SMOKE, p.add(random(.8)), random(.2));
                sound(level, p, "air_whoosh", 3, 1.3f);
            }
            case "punch" -> { shatter(level, p, 2); clash(level, p, 1.1f, "punch_impact"); sound(level, p, "heavy_punch", 3, 1f); sound(level, p, "body_thud", 3, 1f); shake = .6f; }
            case "kick" -> { shatter(level, p, 2); kick(level, p); shake = .9f; }
            case "block" -> { clash(level, p, .7f, "punch_impact"); sound(level, p, "body_thud", 2, 1.3f); shake = .35f; }
            case "torso" -> { clash(level, p, .9f, "heavy_punch"); sound(level, p, "body_thud", 3, .85f); shake = .65f; }
            case "catch" -> { sound(level, p, "leg_catch", 3, 1f); sound(level, p, "body_thud", 2, 1.4f); spawn(level, ParticleTypes.SMALL_GUST, p, Vec3.ZERO); shake = .2f; }
            case "throw" -> sound(level, p, "spinning_throw", 3, 1f);
            case "burst" -> { GroundHoles.dig(level, surface(level, p), 40); ground(level, p, 70, .5f, "dirt_break", false); sound(level, p, "rumble", 3, 1f); erupt(level, p); }
            case "emerge" -> { GroundHoles.dig(level, surface(level, p), 12); ground(level, p, 100, .7f, "dirt_break", true); sound(level, p, "ground_impact", 2, 1.2f); erupt(level, p); shake = .6f; }
            case "land" -> { ground(level, p, 45, .6f, "ground_impact", true); shake = .7f; }
            case "slam" -> {
                Vec3 s = surface(level, p);
                for (Vec3 o : new Vec3[]{new Vec3(1, 0, 0), new Vec3(-1, 0, 0), new Vec3(0, 0, 1), new Vec3(0, 0, -1)})
                    GroundHoles.dig(level, s.add(o), 140);
                ground(level, p, 120, 1.3f, "ground_impact", true);
                erupt(level, p);
                sound(level, p, "tail", 3, 1f);
                shake = 1.4f;
            }
            case "crash" -> {
                // Two blocks beside the body, so it does not hang over a hole
                Vec3 s = surface(level, p), side = ClientFight.world(0, 0, 1).subtract(ClientFight.world(0, 0, 0));
                GroundHoles.dig(level, s.add(side.scale(1.2)), 600);
                GroundHoles.dig(level, s.subtract(side.scale(1.2)), 600);
                ground(level, p, 100, 1.1f, "ground_impact", true);
                erupt(level, p);
                sound(level, p, "tail", 3, .9f);
                shake = 1.3f;
            }
            case "final" -> {
                shatter(level, p, 3);
                clash(level, p, 1.7f * ClientFight.config.finalKickStrength, "final_impact");
                sound(level, p, "sonic_wave", 4, .9f);
                sound(level, p, "body_thud", 4, .7f);
                sound(level, p, "tail", 4, 1f);
                spawn(level, ParticleTypes.SONIC_BOOM, p, Vec3.ZERO);
                RINGS.add(new Ring(p.add(0, -.9, 0), true, 2f));
                dust(level, p.add(0, -1, 0), 70);
                shake = 1.9f;
            }
            default -> {}
        }
    }

    private static void clash(ClientLevel level, Vec3 p, float size, String sound) {
        RINGS.add(new Ring(p, false, 0.6f * size));
        flash = Math.min(.7f, 0.35f * size + 0.1f);
        spawn(level, ParticleTypes.GUST, p, Vec3.ZERO);
        Vec3 along = ClientFight.world(1, 0, 0).subtract(ClientFight.world(0, 0, 0));
        for (int i = -3; i <= 3; i++)
            if (i != 0) spawn(level, ParticleTypes.SMALL_GUST, p.add(along.scale(i * .35 * size)), Vec3.ZERO);
        for (int i = 0; i < 26 * size * ClientFight.config.particleIntensity; i++) {
            Vec3 v = random(1).normalize();
            spawn(level, i % 2 == 0 ? ParticleTypes.WHITE_SMOKE : ParticleTypes.DUST_PLUME,
                    p.add(v.scale(.2 + RANDOM.nextDouble() * .4)), v.scale(.08 + RANDOM.nextDouble() * .22));
        }
        sound(level, p, sound, 3, 1f);
        if (size > 1) sound(level, p, "sonic_wave", 3, 1f);
    }

    /** Kicks sweep sideways in arcs instead of bursting like a punch. */
    private static void kick(ClientLevel level, Vec3 p) {
        clash(level, p, .9f, "kick_impact");
        Vec3 side = ClientFight.world(0, 0, 1).subtract(ClientFight.world(0, 0, 0));
        for (int i = -4; i <= 4; i++) {
            Vec3 q = p.add(side.scale(i * .3)).add(0, -i * i * .04, 0);
            if (i % 2 == 0) spawn(level, ParticleTypes.SWEEP_ATTACK, q, Vec3.ZERO);
            spawn(level, ParticleTypes.DUST_PLUME, q, side.scale(i * .05).add(0, .05, 0));
        }
    }

    /** Shockwave damage: blocks on both sides of the impact, clear of the fighters' feet. Client only. */
    private static void shatter(ClientLevel level, Vec3 p, int perSide) {
        Vec3 along = ClientFight.world(1, 0, 0).subtract(ClientFight.world(0, 0, 0));
        Vec3 side = ClientFight.world(0, 0, 1).subtract(ClientFight.world(0, 0, 0));
        Vec3 floor = surface(level, p.add(0, -1, 0));
        for (int i = 0; i < perSide * 2; i++) {
            Vec3 at = floor.add(side.scale((i % 2 == 0 ? 1 : -1) * (1.6 + i / 2))).add(along.scale(i / 2 - .5));
            GroundHoles.dig(level, surface(level, at), 90 + i * 8);
            erupt(level, at);
        }
        GroundCracks.impact(level, floor);
    }

    /** Dirt column: fast chunks in the middle, slow soft dust around them. */
    private static void erupt(ClientLevel level, Vec3 p) {
        p = surface(level, p);
        BlockState under = level.getBlockState(BlockPos.containing(p.x, p.y - 1.5, p.z));
        for (int i = 0; i < 50 * ClientFight.config.particleIntensity; i++) {
            Vec3 out = random(1).multiply(1, 0, 1);
            if (!under.isAir())
                spawn(level, new BlockParticleOption(ParticleTypes.BLOCK, under), p.add(out.scale(.5)).add(0, .2, 0),
                        out.add(0, .6 + RANDOM.nextDouble() * 1.4, 0));
            if (i % 2 == 0) spawn(level, ParticleTypes.DUST_PLUME, p.add(out.scale(1.6)), out.scale(.2).add(0, .15, 0));
        }
    }

    private static Vec3 surface(ClientLevel level, Vec3 p) {
        double floor = Terrain.floorAt(level, p.x, p.z, p.y);
        return Double.isNaN(floor) ? p : new Vec3(p.x, floor, p.z);
    }

    /** Crater look: cracks, block debris, ripple ring and the matching break sound. */
    private static void ground(ClientLevel level, Vec3 p, int debris, float size, String sound, boolean wave) {
        // Start from the real surface below the point
        double floor = Terrain.floorAt(level, p.x, p.z, p.y);
        if (!Double.isNaN(floor)) p = new Vec3(p.x, floor, p.z);
        GroundCracks.impact(level, p);
        dust(level, p, debris);
        BlockState under = level.getBlockState(BlockPos.containing(p.x, p.y - .5, p.z));
        boolean stone = under.getSoundType() == net.minecraft.world.level.block.SoundType.STONE
                || under.getSoundType() == net.minecraft.world.level.block.SoundType.DEEPSLATE;
        sound(level, p, stone ? "stone_break" : "dirt_break", 2, 1f);
        if (!sound.endsWith("_break")) sound(level, p, sound, 3, 1f);
        if (wave) {
            RINGS.add(new Ring(p.add(0, .1, 0), true, size));
            shake = Math.max(shake, size);
        }
    }

    /** Dust and flying debris using whatever block is underfoot. */
    private static void dust(ClientLevel level, Vec3 p, int count) {
        BlockState ground = level.getBlockState(BlockPos.containing(p.x, p.y - 0.5, p.z));
        for (int i = 0; i < count * ClientFight.config.particleIntensity; i++) {
            Vec3 pos = p.add((RANDOM.nextDouble() - .5) * 1.8, 0.15, (RANDOM.nextDouble() - .5) * 1.8);
            if (!ground.isAir())
                spawn(level, new BlockParticleOption(ParticleTypes.BLOCK, ground), pos, random(0.5).add(0, 0.5, 0));
            if (i % 4 == 0) spawn(level, ParticleTypes.POOF, pos, random(0.15));
        }
    }

    private static Vec3 random(double s) {
        return new Vec3((RANDOM.nextDouble() - .5) * s, (RANDOM.nextDouble() - .5) * s, (RANDOM.nextDouble() - .5) * s);
    }

    private static void spawn(ClientLevel level, ParticleOptions type, Vec3 p, Vec3 v) {
        if (ClientFight.config.particleIntensity > 0) level.addParticle(type, p.x, p.y, p.z, v.x, v.y, v.z);
    }

    private static void sound(ClientLevel level, Vec3 p, String name, float volume, float pitch) {
        var config = ClientFight.config;
        if (!config.sounds) return;
        Identifier id = Identifier.fromNamespaceAndPath("pixydualclash", name);
        if (!config.customSounds) id = Identifier.withDefaultNamespace(
                name.endsWith("_break") ? "block.gravel.break"
                : name.contains("whoosh") || name.contains("throw") ? "entity.player.attack.sweep"
                : "entity.generic.explode");
        float varied = pitch * (1 + (RANDOM.nextFloat() - .5f) * 2 * config.pitchVariation);
        level.playLocalSound(p.x, p.y, p.z, SoundEvent.createVariableRangeEvent(id), SoundSource.PLAYERS,
                volume * config.soundVolume, varied, false);
    }
}
