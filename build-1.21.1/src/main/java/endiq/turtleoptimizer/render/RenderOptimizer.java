package endiq.turtleoptimizer.render;

import endiq.turtleoptimizer.Aggression;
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
 * <p>A pure type filter barely helps in a CPvP 1v1, and it is worth being honest about that. A fight
 * happens inside a few blocks, so a distance filter almost never fires, and most of what fills the screen -
 * explosion smoke, crystal blasts, totem pops - is flagged {@code alwaysShow} and therefore exempt by
 * design. What a fight does produce is a long tail of smoke, block dust and crit sparks, each alive for a
 * second or more and each ticked and rebuilt every frame. That tail is what this bounds.</p>
 *
 * <p>The budget only ever refuses <em>new</em> decoration. It never touches a type the game considers
 * essential, and it never shortens a lifetime, so nothing that was going to tell you something gets cut
 * short.</p>
 *
 * <h2>What this is not</h2>
 *
 * <p>Not a profiler result. The bounds are reasoned from how the particle system works, not measured on a
 * specific machine, so the real gain depends on how many particles your fights actually produce. It also
 * cannot touch what most often limits frames in practice: render distance, simulation distance and
 * shaders.</p>
 */
public final class RenderOptimizer {

    /**
     * Distance past which decorative particles are skipped, squared.
     *
     * <p>Scales with the aggression level. Deliberately tight at the top tier: a 1v1 happens within a
     * few blocks, so this only catches decoration far from the action. No information particle is ever
     * subject to it.</p>
     */
    public static double farDecorationSq() {
        return Aggression.decorationDistanceSq();
    }

    /**
     * How many particles may be alive at once before new decoration is refused.
     *
     * <p>Scales with the aggression level: 1200 at normal through to 500 at extreme. {@code alwaysShow}
     * particles are never subject to it, so a blast or a totem is never refused. It exists to stop a
     * pile-up (a raid, a fire, someone spamming crystals) from turning a frame budget into a slideshow.</p>
     */
    public static int decorationBudget() {
        return Aggression.decorationBudget();
    }

    private RenderOptimizer() {
    }

    /** True when decorative particles may be dropped. */
    public static boolean enabled() {
        return OptimizerConfig.isEnabled(OptimizerFeature.RENDER);
    }

    /**
     * Decorative particles this mod has admitted since the count was last reset.
     *
     * <p>Held here rather than in the particle mixin. A mixin class may only contain private members -
     * Mixin merges anything else into the target and rejects the mixin at application time with
     * "contains non-private static method". Reset is a public operation the rest of the mod calls, so it
     * cannot live in a mixin at all.</p>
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
