package endiq.turtleoptimizer.render;

import endiq.turtleoptimizer.Aggression;
import endiq.turtleoptimizer.OptimizerConfig;
import endiq.turtleoptimizer.OptimizerFeature;

/**
 * Frame time work for CPvP: bounds how many decorative particles the client keeps alive.
 *
 * <p>Identical policy to the 1.19.2 module, and for the same reason: every live particle is ticked on the
 * client thread and rebuilt into a vertex buffer whenever its render type is flushed, every frame,
 * visible or not. Vanilla's cap is more than a fight can usefully show.</p>
 *
 * <p>The filter reads {@code ParticleType#shouldAlwaysSpawn()}, the game's own statement about which
 * particles must appear even with particle mode turned down. Those are never filtered and never budgeted,
 * so a blast or a totem can never be lost. Only decoration is bounded.</p>
 */
public final class RenderOptimizer {

    private RenderOptimizer() {
    }

    /** True when decorative particles may be dropped. */
    public static boolean enabled() {
        return OptimizerConfig.isEnabled(OptimizerFeature.RENDER);
    }

    /** Distance past which decoration is skipped, squared. Scales with the level. */
    public static double farDecorationSq() {
        return Aggression.decorationDistanceSq();
    }

    /** How many particles may be alive before new decoration is refused. Scales with the level. */
    public static int decorationBudget() {
        return Aggression.decorationBudget();
    }

    /**
     * Decorative particles this mod has admitted since the count was last reset.
     *
     * <p>Held here rather than in the particle mixin. A mixin class may only contain private methods -
     * anything else is treated as a method to merge into the target, and Mixin rejects it at
     * application time with "contains non-private static method". Reset is a public operation the rest of
     * the mod needs to call, so it cannot live in a mixin at all.</p>
     */
    private static int admittedParticles;

    /** Counts one decorative particle this mod allowed through. */
    public static void onParticleAdmitted() {
        admittedParticles++;
    }

    /** How much decoration has been admitted since the last reset. */
    public static int admittedParticles() {
        return admittedParticles;
    }

    /** Called on disconnect: the budget is per session, not per process. */
    public static void resetParticleBudget() {
        admittedParticles = 0;
    }
}
