package dev.pixy.dualclash.config;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import dev.pixy.dualclash.timeline.Script;
import net.fabricmc.loader.api.FabricLoader;

import java.nio.file.Files;
import java.nio.file.Path;

public final class DualClashConfig {
    public double animationSpeed = 1.0;
    public double durationMinutes = 2.0;
    public boolean brokenBlocks = true;
    public boolean useSmoothAnimations = true;
    public boolean overcast = true;
    public boolean useOtherModLocomotion = false;
    public double slowMotionFactor = 2.5;
    public int slowMotionTicks = 14;
    public float stagingDistance = 30;
    public String cameraMode = "cinematic";
    public float cameraDistance = 1.0f;
    public float cameraShake = 1.0f;
        public float shockwaveRadius = 5.0f;
    public float particleIntensity = 1.0f;
    public float finalKickStrength = 1.0f;
    public boolean sounds = true;
    public boolean customSounds = true;
    public float soundVolume = 1.0f;
    public float pitchVariation = 0.06f;
    public boolean groundCracks = true;

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

    public static DualClashConfig load() {
        Path path = FabricLoader.getInstance().getConfigDir().resolve("pixydualclash.json");
        try {
            if (Files.exists(path)) {
                DualClashConfig c = GSON.fromJson(Files.readString(path), DualClashConfig.class);
                if (c != null) return c.clamp();
            }
            DualClashConfig c = new DualClashConfig();
            Files.writeString(path, GSON.toJson(c));
            return c;
        } catch (Exception e) {
            org.slf4j.LoggerFactory.getLogger("pixydualclash").error("Bad config, using defaults", e);
            return new DualClashConfig();
        }
    }

    private DualClashConfig clamp() {
        durationMinutes = Math.max(1.5, Math.min(6, durationMinutes));
        animationSpeed = Math.max(0.25, Math.min(4, animationSpeed));
        finalKickStrength = Math.max(0.3f, Math.min(2, finalKickStrength));
        particleIntensity = Math.max(0, Math.min(3, particleIntensity));
        stagingDistance = Math.max(20, Math.min(60, stagingDistance));
        soundVolume = Math.max(0, Math.min(2, soundVolume));
        pitchVariation = Math.max(0, Math.min(.5f, pitchVariation));
        if (!"free".equals(cameraMode)) cameraMode = "cinematic";
        return this;
    }

    public Script script() {
        return new Script(stagingDistance / 2, durationMinutes, animationSpeed, slowMotionFactor, slowMotionTicks);
    }
}
