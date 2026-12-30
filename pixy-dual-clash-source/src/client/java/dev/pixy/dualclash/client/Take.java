package dev.pixy.dualclash.client;

import com.google.gson.Gson;
import com.google.gson.reflect.TypeToken;
import dev.pixy.dualclash.config.DualClashConfig;
import net.fabricmc.loader.api.FabricLoader;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/** Everything needed to rebuild a performance at the same world time, e.g. inside a replay. */
final class Take {
    long start, end = Long.MAX_VALUE, pausedAt = -1;
    double x, y, z;
    float yaw;
    Terrain.Side back, front;
    String attacker, defender;
    DualClashConfig config;
    List<long[]> pauses = new ArrayList<>();

    private transient dev.pixy.dualclash.timeline.Script script;

    dev.pixy.dualclash.timeline.Script script() {
        if (script == null) script = config.script();
        return script;
    }

    /** Real ticks of choreography elapsed at this world time. */
    long elapsed(long now) {
        long e = now - start;
        for (long[] p : pauses) e -= Math.max(0, Math.min(now, p[1]) - p[0]);
        if (pausedAt >= 0 && now > pausedAt) e -= now - pausedAt;
        return e;
    }

    private static final Gson GSON = new Gson();
    private static final Path FILE = FabricLoader.getInstance().getConfigDir().resolve("pixydualclash-takes.json");
    static final List<Take> ALL = new ArrayList<>();

    static void load() {
        ALL.clear();
        try {
            if (Files.exists(FILE)) {
                List<Take> list = GSON.fromJson(Files.readString(FILE), new TypeToken<List<Take>>() {}.getType());
                if (list != null) ALL.addAll(list);
            }
        } catch (Exception e) {
            org.slf4j.LoggerFactory.getLogger("pixydualclash").error("Could not read takes", e);
        }
    }

    static void save() {
        try {
            while (ALL.size() > 50) ALL.remove(0);
            Files.writeString(FILE, GSON.toJson(ALL));
        } catch (Exception e) {
            org.slf4j.LoggerFactory.getLogger("pixydualclash").error("Could not save takes", e);
        }
    }
}
