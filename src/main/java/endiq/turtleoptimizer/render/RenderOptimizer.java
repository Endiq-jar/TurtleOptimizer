package endiq.turtleoptimizer.render;

import net.minecraft.client.MinecraftClient;
import net.minecraft.particle.ParticleEffect;
import net.minecraft.particle.ParticleType;

import endiq.turtleoptimizer.OptimizerConfig;
import endiq.turtleoptimizer.OptimizerFeature;

/**
 * Frame time work for CPvP: keeps the particles that carry information and drops the ones that do not.
 *
 * <h2>Why particles</h2>
 *
 * <p>In a fight, particles - not geometry - are usually what costs frames. Every particle is ticked on the
 * client thread, collision checked, and then submitted as its own draw call within its texture sheet. The
 * cost therefore scales with the particle count, not with how many pixels are covered. Vanilla's own cap
 * is 16384 particles and 4096 per group, which is far more than a fight can usefully show.</p>
 *
 * <h2>What is dropped, and what is never dropped</h2>
 *
 * <p>Rather than a hand written list of types that looked expensive, this uses
 * {@link ParticleType#shouldAlwaysSpawn()}. That flag is the game's own statement about which particles
 * must appear even when the player has turned particles down, and it is set on exactly the ones that carry
 * information: explosions and their smoke, totem pops, crits, damage indicators. Those are never touched.
 * Everything else - ambient smoke, block dust, drips, splashes, embers - is decoration, and dropping
 * decoration cannot hide something you would act on.</p>
 *
 * <p>Distance is the second filter. Decoration beyond {@link #FAR_DECORATION_SQ} is not worth a particle
 * slot; information is kept at any distance. Near the player and near your opponent, everything survives.</p>
 *
 * <h2>What is deliberately not done</h2>
 *
 * <p>Shortening particle lifetimes, and capping how many particles a single group may hold. Both are easy
 * wins on paper, but a shortened lifetime on the wrong type makes a totem pop or a damage indicator
 * disappear before you can read it, and a per-group cap can silently starve a group that only becomes
 * busy at the exact moment it matters. Trading information for frames is how this kind of mod gets people
 * killed, so this one only removes particles that never told you anything.</p>
 */
public final class RenderOptimizer {

    /**
     * Squared distance past which decoration is skipped.
     *
     * <p>32 blocks is roughly the distance at which a decorative particle is a single pixel. Vanilla's
     * render distance already fades entity nametags and outlines around here.</p>
     */
    private static final double FAR_DECORATION_SQ = 32.0D * 32.0D;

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
     * effects, so it does no allocation, no map lookup and no world queries. The only state it reads is a
     * few doubles off the local player.</p>
     *
     * @return {@code true} when the particle should be created
     */
    public static boolean allowParticle(ParticleEffect effect, double x, double y, double z) {
        if (!enabled() || effect == null) {
            return true;
        }
        ParticleType<?> type = effect.getType();
        if (type == null || type.shouldAlwaysSpawn()) {
            // Explosions, totems, crits, damage indicators: always kept, at any distance.
            return true;
        }
        MinecraftClient client = MinecraftClient.getInstance();
        if (client.player == null) {
            return true;
        }
        double dx = x - client.player.getX();
        double dy = y - client.player.getY();
        double dz = z - client.player.getZ();
        return dx * dx + dy * dy + dz * dz <= FAR_DECORATION_SQ;
    }
}
