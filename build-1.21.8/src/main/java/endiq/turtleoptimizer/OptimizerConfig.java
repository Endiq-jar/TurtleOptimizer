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
    /** Elytra fireworks: spawn the rocket locally so the boost starts immediately. */
    public static boolean fireworkOptimizer = true;
    /** Experience bottles: instant flight and an immediate splash at the landing spot. */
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
    /** Do not let the client's 4 tick item use repeat swallow a click. */
    public static boolean itemUseOptimizer = true;
    /**
     * CPvP frame time: drop decorative particles, keep the ones that carry information.
     *
     * <p>This is the only optimizer that changes what you see, so it is also the only one worth switching
     * off if you disagree with its judgement about which particles matter.</p>
     */
    public static boolean renderOptimizer = true;

    /** Nothing predicts. */
    public static final int OFF = 0;
    /** Every optimizer, with conservative reconciliation windows. */
    public static final int NORMAL = 1;
    /** Extra network updates, longer prediction life, tighter input thresholds. */
    public static final int AGGRESSIVE = 2;
    /** Also drops client-only pacing guards (item use repeat, attack cooldown). */
    public static final int EXTREME = 3;

    /**
     * How hard the mod pushes. {@link #NORMAL} is the safe tier; {@link #AGGRESSIVE} additionally
     * spends bandwidth on extra updates and keeps predictions alive longer; {@link #EXTREME} also drops
     * the client-only guards that vanilla uses for pacing rather than fairness.
     *
     * <p>Written to the config as the number, so editing it by hand is just {@code level=2}.</p>
     */
    public static int level = EXTREME;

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
        // The level has to be resolved first: isEnabled() consults it, so reading the per-feature
        // flags before it would evaluate them against the default level instead of the user's.
        level = clampLevel(readInt("level", level));
        // Migration: an older config only had the boolean master switch.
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
            // The item use guard is a client-only pacing decision, so it only goes at the top tier.
            case ITEM_USE -> itemUseOptimizer && atLeast(EXTREME);
            // Frame time work, useful at every level including normal.
            case RENDER -> renderOptimizer;
        };
    }

    /**
     * The player's stored choice for one optimizer, ignoring the level.
     *
     * <p>{@link #isEnabled(OptimizerFeature)} is what the prediction code asks; this is what the config
     * file stores. Keeping them separate is what lets someone switch the whole mod off without losing
     * which optimizers they had chosen.</p>
     */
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

    /** True when the configured level is at least {@code wanted}. */
    public static boolean atLeast(int wanted) {
        return level >= wanted;
    }

    public static boolean extreme() {
        return level >= EXTREME;
    }

    public static boolean aggressive() {
        return level >= AGGRESSIVE;
    }

    /**
     * Change one optimizer's stored preference. Used by the in-game screen.
     *
     * <p>Does not save on its own; the caller decides when to persist, so a screen can batch changes.</p>
     */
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

    public static void save() {
        // Persist the player's preference, not the effective value: saving while the level is OFF must
        // not wipe the per-optimizer choices they made.
        for (OptimizerFeature feature : OptimizerFeature.values()) {
            VALUES.setProperty(feature.configKey(), Boolean.toString(preference(feature)));
        }
        VALUES.setProperty("level", Integer.toString(level));
        VALUES.setProperty("debugLogging", Boolean.toString(debugLogging));
        try {
            Files.createDirectories(PATH.getParent());
            try (OutputStream out = Files.newOutputStream(PATH)) {
                VALUES.store(out, "Turtle Optimizer - level 0=off 1=normal 2=aggressive 3=extreme");
            }
        } catch (IOException e) {
            LOGGER.warn("Could not write {}", PATH, e);
        }
    }

    public static void setLevel(int value) {
        level = clampLevel(value);
        save();
    }

    /** One line describing the whole config, used for the startup log. */
    public static String summary() {
        StringBuilder builder = new StringBuilder("level=").append(level)
                .append(" (").append(levelName()).append(')');
        for (OptimizerFeature feature : OptimizerFeature.values()) {
            builder.append(", ").append(feature.configKey()).append('=').append(isEnabled(feature));
        }
        return builder.toString();
    }

    public static String levelName() {
        return switch (level) {
            case OFF -> "off";
            case NORMAL -> "normal";
            case AGGRESSIVE -> "aggressive";
            default -> "extreme";
        };
    }

    public static void debug(String message, Object... args) {
        if (debugLogging) {
            LOGGER.info("[optimizer] " + message, args);
        }
    }

    private static int clampLevel(int value) {
        return Math.max(OFF, Math.min(EXTREME, value));
    }

    private static boolean read(String key, boolean fallback) {
        String raw = VALUES.getProperty(key);
        return raw == null ? fallback : Boolean.parseBoolean(raw.trim());
    }

    private static int readInt(String key, int fallback) {
        String raw = VALUES.getProperty(key);
        if (raw == null) {
            return fallback;
        }
        try {
            return Integer.parseInt(raw.trim());
        } catch (NumberFormatException e) {
            return fallback;
        }
    }
}
