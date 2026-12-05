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
 * Tiny dependency-free config, identical in semantics to the 1.19.2 module.
 *
 * <p>Stored in {@code .minecraft/config/turtleoptimizer.properties}. Plain public static fields so the
 * settings screen and the debug log can read them without allocating.</p>
 */
public final class OptimizerConfig {

    public static final Logger LOGGER = LoggerFactory.getLogger("turtleoptimizer");

    private static final Path PATH = FabricLoader.getInstance().getConfigDir().resolve("turtleoptimizer.properties");
    private static final Properties VALUES = new Properties();

    public static boolean anchorOptimizer = true;
    public static boolean crystalOptimizer = true;
    public static boolean projectileOptimizer = true;
    public static boolean fireworkOptimizer = true;
    public static boolean xpBottleOptimizer = true;
    public static boolean potionOptimizer = true;
    public static boolean consumableOptimizer = true;
    public static boolean totemOptimizer = true;
    public static boolean totemAntiGhost = true;
    public static boolean hitOptimizer = true;
    public static boolean pvpOptimizer = true;
    public static boolean maceOptimizer = true;
    public static boolean inputOptimizer = true;
    public static boolean itemUseOptimizer = true;
    public static boolean renderOptimizer = true;

    /** Nothing predicts. */
    public static final int OFF = 0;
    /** Every optimizer, with conservative reconciliation windows. */
    public static final int NORMAL = 1;
    /** Extra network updates, longer prediction life, tighter input thresholds. */
    public static final int AGGRESSIVE = 2;
    /** Also drops client-only pacing guards and tightens the frame budget. */
    public static final int EXTREME = 3;

    public static int level = EXTREME;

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
        // The level has to be resolved first: isEnabled() consults it, so reading the per-feature flags
        // before it would evaluate them against the default level instead of the user's.
        level = clampLevel(readInt("level", level));
        if (VALUES.getProperty("level") == null && VALUES.getProperty("aggressive") != null) {
            level = Boolean.parseBoolean(VALUES.getProperty("aggressive").trim()) ? EXTREME : OFF;
        }
        for (OptimizerFeature feature : OptimizerFeature.values()) {
            set(feature, read(feature.configKey(), preference(feature)));
        }
        debugLogging = read("debugLogging", debugLogging);
        save();
        LOGGER.info("Loaded: {}", summary());
    }

    /** True when the given optimizer should run at the current level. */
    public static boolean isEnabled(OptimizerFeature feature) {
        if (level == OFF) {
            return false;
        }
        return switch (feature) {
            case ANCHOR -> anchorOptimizer;
            case CRYSTAL -> crystalOptimizer;
            case PROJECTILE -> projectileOptimizer;
            case FIREWORK -> fireworkOptimizer;
            case XP_BOTTLE -> xpBottleOptimizer;
            case POTION -> potionOptimizer;
            case CONSUMABLE -> consumableOptimizer;
            case TOTEM -> totemOptimizer;
            case TOTEM_ANTI_GHOST -> totemAntiGhost;
            case HIT -> hitOptimizer;
            case PVP -> pvpOptimizer && atLeast(AGGRESSIVE);
            case MACE -> maceOptimizer;
            case INPUT -> inputOptimizer;
            case ITEM_USE -> itemUseOptimizer && atLeast(EXTREME);
            case RENDER -> renderOptimizer;
        };
    }

    /** The player's stored choice for one optimizer, ignoring the level. */
    public static boolean preference(OptimizerFeature feature) {
        return switch (feature) {
            case ANCHOR -> anchorOptimizer;
            case CRYSTAL -> crystalOptimizer;
            case PROJECTILE -> projectileOptimizer;
            case FIREWORK -> fireworkOptimizer;
            case XP_BOTTLE -> xpBottleOptimizer;
            case POTION -> potionOptimizer;
            case CONSUMABLE -> consumableOptimizer;
            case TOTEM -> totemOptimizer;
            case TOTEM_ANTI_GHOST -> totemAntiGhost;
            case HIT -> hitOptimizer;
            case PVP -> pvpOptimizer;
            case MACE -> maceOptimizer;
            case INPUT -> inputOptimizer;
            case ITEM_USE -> itemUseOptimizer;
            case RENDER -> renderOptimizer;
        };
    }

    /** Change one optimizer's stored preference. Used by the settings screen. */
    public static void setPreference(OptimizerFeature feature, boolean value) {
        set(feature, value);
    }

    private static void set(OptimizerFeature feature, boolean value) {
        switch (feature) {
            case ANCHOR -> anchorOptimizer = value;
            case CRYSTAL -> crystalOptimizer = value;
            case PROJECTILE -> projectileOptimizer = value;
            case FIREWORK -> fireworkOptimizer = value;
            case XP_BOTTLE -> xpBottleOptimizer = value;
            case POTION -> potionOptimizer = value;
            case CONSUMABLE -> consumableOptimizer = value;
            case TOTEM -> totemOptimizer = value;
            case TOTEM_ANTI_GHOST -> totemAntiGhost = value;
            case HIT -> hitOptimizer = value;
            case PVP -> pvpOptimizer = value;
            case MACE -> maceOptimizer = value;
            case INPUT -> inputOptimizer = value;
            case ITEM_USE -> itemUseOptimizer = value;
            case RENDER -> renderOptimizer = value;
        }
    }

    public static boolean atLeast(int wanted) {
        return level >= wanted;
    }

    public static boolean extreme() {
        return level >= EXTREME;
    }

    public static boolean aggressive() {
        return level >= AGGRESSIVE;
    }

    public static void save() {
        // Persist the preference, not the effective value: saving while the level is OFF must not wipe
        // the per-optimizer choices.
        for (OptimizerFeature feature : OptimizerFeature.values()) {
            VALUES.setProperty(feature.configKey(), Boolean.toString(preference(feature)));
        }
        VALUES.setProperty("level", Integer.toString(level));
        VALUES.setProperty("debugLogging", Boolean.toString(debugLogging));
        try {
            Files.createDirectories(PATH.getParent());
            try (OutputStream out = Files.newOutputStream(PATH)) {
                VALUES.store(out, "Turtle Optimizer for 26.4 - level 0=off 1=normal 2=aggressive 3=extreme");
            }
        } catch (IOException e) {
            LOGGER.warn("Could not write {}", PATH, e);
        }
    }

    public static void setLevel(int value) {
        level = clampLevel(value);
        save();
    }

    public static String levelName() {
        return switch (level) {
            case OFF -> "off";
            case NORMAL -> "normal";
            case AGGRESSIVE -> "aggressive";
            default -> "extreme";
        };
    }

    public static String summary() {
        StringBuilder builder = new StringBuilder("level=").append(level)
                .append(" (").append(levelName()).append(')');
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

    private static int clampLevel(int value) {
        return Math.max(OFF, Math.min(EXTREME, value));
    }

    private static int readInt(String key, int fallback) {
        String raw = VALUES.getProperty(key);
        if (raw == null) {
            return fallback;
        }
        try {
            return Integer.parseInt(raw.trim());
        } catch (NumberFormatException e) {
            LOGGER.warn("Bad number for {}: {}", key, raw);
            return fallback;
        }
    }

    private static boolean read(String key, boolean fallback) {
        String raw = VALUES.getProperty(key);
        return raw == null ? fallback : Boolean.parseBoolean(raw.trim());
    }
}
