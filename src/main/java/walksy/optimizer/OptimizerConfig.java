package walksy.optimizer;

import net.fabricmc.loader.api.FabricLoader;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.nio.file.Files;
import java.util.Properties;

public record OptimizerConfig(boolean preview, boolean instantBreak, boolean fastInput,
                              boolean instantAnchors, AnchorMode anchorMode, boolean predictAnchorTerrain,
                              boolean totemAntiGhost, boolean instantTotems, boolean instantConsumables,
                              boolean hideExplosionParticles, boolean deferExplosionMeshes, int timeoutTicks) {
    static OptimizerConfig load() {
        var path = FabricLoader.getInstance().getConfigDir().resolve("turtleoptimizer.properties");
        var settings = new Properties();
        settings.setProperty("preview", "true");
        settings.setProperty("instantBreak", "true");
        settings.setProperty("fastInput", "true");
        settings.setProperty("instantAnchors", "true");
        settings.setProperty("anchorMode", "VISUAL");
        settings.setProperty("predictAnchorTerrain", "true");
        settings.setProperty("totemAntiGhost", "true");
        settings.setProperty("instantTotems", "true");
        settings.setProperty("instantConsumables", "true");
        settings.setProperty("hideExplosionParticles", "true");
        settings.setProperty("deferExplosionMeshes", "true");
        settings.setProperty("timeoutTicks", "12");
        try {
            if (Files.exists(path)) {
                try (var reader = Files.newBufferedReader(path)) {
                    settings.load(reader);
                }
            } else {
                try (var writer = Files.newBufferedWriter(path)) {
                    settings.store(writer, "TurtleOptimizer - restart Minecraft after editing");
                }
            }
        } catch (IOException | IllegalArgumentException e) {
            LoggerFactory.getLogger("TurtleOptimizer").warn("Could not load settings", e);
        }
        int timeout = 12;
        try {
            timeout = Math.max(2, Math.min(60, Integer.parseInt(settings.getProperty("timeoutTicks"))));
        } catch (NumberFormatException ignored) {
            // Keep the default for malformed values.
        }
        return new OptimizerConfig(Boolean.parseBoolean(settings.getProperty("preview")),
                Boolean.parseBoolean(settings.getProperty("instantBreak")),
                Boolean.parseBoolean(settings.getProperty("fastInput")),
                Boolean.parseBoolean(settings.getProperty("instantAnchors")),
                AnchorMode.parse(settings.getProperty("anchorMode")),
                Boolean.parseBoolean(settings.getProperty("predictAnchorTerrain")),
                Boolean.parseBoolean(settings.getProperty("totemAntiGhost")),
                Boolean.parseBoolean(settings.getProperty("instantTotems")),
                Boolean.parseBoolean(settings.getProperty("instantConsumables")),
                Boolean.parseBoolean(settings.getProperty("hideExplosionParticles")),
                Boolean.parseBoolean(settings.getProperty("deferExplosionMeshes")), timeout);
    }

    public boolean anchorsEnabled() {
        return instantAnchors && anchorMode != AnchorMode.OFF;
    }
}
