package endiq.turtleoptimizer;

import net.fabricmc.loader.api.FabricLoader;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;

/**
 * Tiny, dependency free config so every optimizer can be switched on its own.
 *
 * <p>Stored in {@code .minecraft/config/turtleoptimizer.properties}. Everything is plain public
 * static fields so a future settings screen (or the debug log) can read them without allocating.</p>
 */
public final class OptimizerConfig {

    public static final Logger LOGGER = LoggerFactory.getLogger("turtleoptimizer");

    private static final Path PATH = FabricLoader.getInstance().getConfigDir().resolve("turtleoptimizer.properties");
    private static final Properties VALUES = new Properties();

    /** Predict respawn anchor explosions and bed explosions the moment you click. */
    public static boolean anchorOptimizer = true;
    /** Show and break crystals the moment you click, instead of waiting for the server. */
    public static boolean crystalOptimizer = true;
    /** Fly pearls, snowballs, eggs, bottles, potions, arrows and tridents the moment you throw them. */
    public static boolean projectileOptimizer = true;
    /** Experience bottles: instant flight and an immediate orb burst at the landing spot. */
    public static boolean xpBottleOptimizer = true;
    /** Splash and lingering potions burst where they will land, the moment they are thrown. */
    public static boolean potionOptimizer = true;
    /** Finish eating on the client tick the food runs out instead of a ping later. */
    public static boolean consumableOptimizer = true;
    /** Totem of undying: play the pop locally the instant it is used, and never flicker. */
    public static boolean totemOptimizer = true;
    /** Send extra movement updates after a totem so the server cannot leave it ghosted. */
    public static boolean totemAntiGhost = true;
    /** Re-run the entity pick when you click, so a hit is never dropped by a stale target. */
    public static boolean hitOptimizer = true;
    /** Do not let the client's 10 tick attack cooldown swallow a swing. */
    public static boolean pvpOptimizer = true;
    /** Smash attacks (maces) land instantly. No-op on 1.19.2, see the README. */
    public static boolean maceOptimizer = true;
    /** Send movement packets sooner after your input instead of on vanilla's cadence. */
    public static boolean inputOptimizer = true;
    /** Every optimizer in one switch. Turning this off disables prediction but keeps the config. */
    public static boolean aggressive = false;
    /** Print every predicted action to the game log. */
    public static boolean debugLogging = false;

    private static boolean loaded;

    private OptimizerConfig() {
    }

    public static void load() {
        if (loaded) {
            return;
        }
        loaded = true;
        if (Files.exists(PATH)) {
            try (InputStream in = Files.newInputStream(PATH)) {
                VALUES.load(in);
            } catch (IOException e) {
                LOGGER.warn("Could not read {}", PATH, e);
            }
        }
        for (OptimizerFeature feature : OptimizerFeature.values()) {
            set(feature, read(feature.configKey(), isEnabled(feature)));
        }
        aggressive = read("aggressive", aggressive);
        debugLogging = read("debugLogging", debugLogging);
        save();
        LOGGER.info("Loaded: {}", summary());
    }

    /** True when the given optimizer should run. {@code aggressive} is a global kill switch. */
    public static boolean isEnabled(OptimizerFeature feature) {
        if (!aggressive) {
            return false;
        }
        return switch (feature) {
            case ANCHOR -> anchorOptimizer;
            case CRYSTAL -> crystalOptimizer;
            case PROJECTILE -> projectileOptimizer;
            case XP_BOTTLE -> xpBottleOptimizer;
            case POTION -> potionOptimizer;
            case CONSUMABLE -> consumableOptimizer;
            case TOTEM -> totemOptimizer;
            case TOTEM_ANTI_GHOST -> totemAntiGhost;
            case HIT -> hitOptimizer;
            case PVP -> pvpOptimizer;
            case MACE -> maceOptimizer;
            case INPUT -> inputOptimizer;
        };
    }

    private static void set(OptimizerFeature feature, boolean value) {
        switch (feature) {
            case ANCHOR -> anchorOptimizer = value;
            case CRYSTAL -> crystalOptimizer = value;
            case PROJECTILE -> projectileOptimizer = value;
            case XP_BOTTLE -> xpBottleOptimizer = value;
            case POTION -> potionOptimizer = value;
            case CONSUMABLE -> consumableOptimizer = value;
            case TOTEM -> totemOptimizer = value;
            case TOTEM_ANTI_GHOST -> totemAntiGhost = value;
            case HIT -> hitOptimizer = value;
            case PVP -> pvpOptimizer = value;
            case MACE -> maceOptimizer = value;
            case INPUT -> inputOptimizer = value;
        }
    }

    public static void save() {
        for (OptimizerFeature feature : OptimizerFeature.values()) {
            VALUES.setProperty(feature.configKey(), Boolean.toString(isEnabled(feature)));
        }
        VALUES.setProperty("aggressive", Boolean.toString(aggressive));
        VALUES.setProperty("debugLogging", Boolean.toString(debugLogging));
        try {
            Files.createDirectories(PATH.getParent());
            try (OutputStream out = Files.newOutputStream(PATH)) {
                VALUES.store(out, "Turtle Optimizer - every optimizer, on or off");
            }
        } catch (IOException e) {
            LOGGER.warn("Could not write {}", PATH, e);
        }
    }

    public static void setEnabled(OptimizerFeature feature, boolean value) {
        set(feature, value);
        save();
    }

    public static void setAggressive(boolean value) {
        aggressive = value;
        save();
    }

    public static String summary() {
        StringBuilder builder = new StringBuilder("aggressive=").append(aggressive);
        for (OptimizerFeature feature : OptimizerFeature.values()) {
            builder.append(", ").append(feature.configKey()).append('=').append(isEnabled(feature));
        }
        return builder.toString();
    }

    public static void debug(String message, Object... args) {
        if (debugLogging) {
            LOGGER.info("[optimizer] " + message, args);
        }
    }

    private static boolean read(String key, boolean fallback) {
        String raw = VALUES.getProperty(key);
        return raw == null ? fallback : Boolean.parseBoolean(raw.trim());
    }
}
