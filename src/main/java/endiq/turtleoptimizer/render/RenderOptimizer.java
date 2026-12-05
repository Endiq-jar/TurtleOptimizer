package endiq.turtleoptimizer.render;

import net.minecraft.client.MinecraftClient;
import net.minecraft.particle.ParticleEffect;
import net.minecraft.particle.ParticleType;

import endiq.turtleoptimizer.OptimizerConfig;
import endiq.turtleoptimizer.OptimizerFeature;

/**
 * Frame time work for CPvP: bounds how many decorative particles the client keeps alive.
 *
 * <h2>Where the cost actually is</h2>
 *
 * <p>Every live particle is ticked on the client thread, checked against the world for collisions, and
 * rebuilt into a vertex buffer whenever its sheet is flushed - every frame, visible or not. Particles are
 * batched per texture sheet, so the saving here is not draw call count; it is per-particle CPU work.
 * Vanilla's cap is 16384 particles with 4096 per group, far more than a fight can usefully show.</p>
 *
 * <h2>Why a budget and not just a filter</h2>
 *
 * <p>A pure type filter barely helps in a CPvP 1v1, and it is worth being honest about that: a fight
 * happens inside a few blocks, and most of what fills the screen - explosion smoke, crystal blasts, totem
 * pops - is flagged {@code alwaysShow} and therefore exempt. What a fight does produce is a long tail of
 * smoke, block dust and crit sparks, each alive for a second or more. That tail is what this bounds.</p>
 *
 * <p>The budget only ever refuses <em>new</em> decoration. It never touches a particle of a type the game
 * considers essential, and it never shortens a lifetime, so nothing that was already going to tell you
 * something gets cut short.</p>
 */
public final class RenderOptimizer {

    /**
     * Distance past which decorative particles are skipped, squared.
     *
     * <p>Deliberately tight. A 1v1 happens within a few blocks, so this only catches decoration far from
     * the action, and no information particle is ever subject to it.</p>
     */
    private static final double FAR_DECORATION_SQ = 16.0D * 16.0D;

    /**
     * How many decorative particles may be alive at once before new ones are refused.
     *
     * <p>Always-show particles are not counted against this. Chosen to sit comfortably above what a busy
     * fight produces, so in normal play you should never notice it - it exists to stop a pile-up (a raid,
     * a fire, someone spamming crystals) from turning a frame budget into a slideshow.</p>
     */
    private static final int DECORATION_BUDGET = 600;

    private RenderOptimizer() {
    }

    /** True when decorative particles may be dropped. */
    public static boolean enabled() {
        return OptimizerConfig.isEnabled(OptimizerFeature.RENDER);
    }

    /**
     * Decide whether a particle is worth creating.
     *
     * <p>Called for every particle the client tries to spawn, including block break dust and ambient
     * effects, so it avoids allocation and world queries. The budget count is read from the particle
     * manager itself, which is a handful of O(1) queue sizes.</p>
     *
     * @return {@code true} when the particle should be created
     */
    public static boolean allowParticle(ParticleEffect effect, double x, double y, double z) {
        if (!enabled() || effect == null) {
            return true;
        }
        ParticleType<?> type = effect.getType();
        if (type == null || type.shouldAlwaysSpawn()) {
            // Explosions, totems, crits, damage and sweep indicators: always kept, never budgeted.
            return true;
        }
        MinecraftClient client = MinecraftClient.getInstance();
        if (client.player == null) {
            return true;
        }
        double dx = x - client.player.getX();
        double dy = y - client.player.getY();
        double dz = z - client.player.getZ();
        if (dx * dx + dy * dy + dz * dz > FAR_DECORATION_SQ) {
            return false;
        }
        return ParticleCounts.count(client) < DECORATION_BUDGET;
    }
}
