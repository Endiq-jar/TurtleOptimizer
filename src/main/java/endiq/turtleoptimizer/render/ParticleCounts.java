package endiq.turtleoptimizer.render;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleManager;
import net.minecraft.client.particle.ParticleTextureSheet;

import java.util.Map;
import java.util.Queue;

/**
 * Reads the live particle count out of the particle manager.
 *
 * <p>The manager keeps its particles in {@code Map<ParticleTextureSheet, Queue<Particle>>}, one queue per
 * sheet. Summing the queue sizes is O(number of sheets) - a fixed handful - and every {@code size()} is
 * constant time, so this is cheaper and far more reliable than keeping a counter in sync with every place
 * a particle can be added, expired or cleared.</p>
 *
 * <p>Kept separate from {@link RenderOptimizer} so the accessor mixin has one narrow job.</p>
 */
public final class ParticleCounts {

    /** Implemented by {@code ParticleManagerMixin}; never null at runtime. */
    public interface Accessor {
        Map<ParticleTextureSheet, Queue<Particle>> turtle$particles();
    }

    private ParticleCounts() {
    }

    /** Total live particles, or 0 when there is no manager yet (title screen, world load). */
    public static int count(MinecraftClient client) {
        if (client == null || client.particleManager == null) {
            return 0;
        }
        Map<ParticleTextureSheet, Queue<Particle>> particles =
                ((Accessor) client.particleManager).turtle$particles();
        if (particles == null || particles.isEmpty()) {
            return 0;
        }
        int total = 0;
        for (Queue<Particle> queue : particles.values()) {
            if (queue != null) {
                total += queue.size();
            }
        }
        return total;
    }
}
