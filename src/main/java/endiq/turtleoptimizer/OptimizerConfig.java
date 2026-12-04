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

    /** Predict respawn anchor explosions the moment you click, instead of waiting for the server. */
    public static boolean anchorOptimizer = true;
    /** Show and break crystals the moment you click, instead of waiting for the server. */
    public static boolean crystalOptimizer = true;
    /** Fly pearls, snowballs, eggs, bottles, potions, arrows and tridents the moment you throw them. */
    public static boolean projectileOptimizer = true;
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
        anchorOptimizer = read("anchorOptimizer", anchorOptimizer);
        crystalOptimizer = read("crystalOptimizer", crystalOptimizer);
        projectileOptimizer = read("projectileOptimizer", projectileOptimizer);
        debugLogging = read("debugLogging", debugLogging);
        save();
        LOGGER.info("Loaded: anchorOptimizer={}, crystalOptimizer={}, projectileOptimizer={}, debugLogging={}",
                anchorOptimizer, crystalOptimizer, projectileOptimizer, debugLogging);
    }

    public static void save() {
        VALUES.setProperty("anchorOptimizer", Boolean.toString(anchorOptimizer));
        VALUES.setProperty("crystalOptimizer", Boolean.toString(crystalOptimizer));
        VALUES.setProperty("projectileOptimizer", Boolean.toString(projectileOptimizer));
        VALUES.setProperty("debugLogging", Boolean.toString(debugLogging));
        try {
            Files.createDirectories(PATH.getParent());
            try (OutputStream out = Files.newOutputStream(PATH)) {
                VALUES.store(out, "Turtle Optimizer - client side anchor and crystal settings");
            }
        } catch (IOException e) {
            LOGGER.warn("Could not write {}", PATH, e);
        }
    }

    public static void setAnchorOptimizer(boolean value) {
        anchorOptimizer = value;
        save();
    }

    public static void setCrystalOptimizer(boolean value) {
        crystalOptimizer = value;
        save();
    }

    public static void setProjectileOptimizer(boolean value) {
        projectileOptimizer = value;
        save();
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
