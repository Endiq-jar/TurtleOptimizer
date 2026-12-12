package endiq.turtleoptimizer.mixin;

import net.minecraft.client.Minecraft;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleEngine;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.particles.ParticleType;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import endiq.turtleoptimizer.render.RenderOptimizer;

/**
 * Drops decorative particles before they are ever allocated, and bounds the decorative tail.
 *
 * <p>26.4 names: {@code ParticleManager} is {@code ParticleEngine}, {@code ParticleEffect} is
 * {@code ParticleOptions}, {@code ParticleTextureSheet} is {@code ParticleRenderType}. The
 * {@code particles} field and {@code createParticle} both survive under the same names, which is why
 * this is the one piece of the 1.19.2 mod that ports without a redesign.</p>
 *
 * <p>Cancelling at {@code createParticle} means the factory is never invoked, no {@link Particle} is
 * constructed, and nothing is queued for a tick or a geometry rebuild. Hooking the render path would be
 * too late.</p>
 */
@Mixin(ParticleEngine.class)
public class ParticleEngineMixin {

    /**
     * Decorative particles this mod has admitted, counted rather than read off the engine.
     *
     * <p>Shadowing the engine's own collections is not safe across versions. {@code particles} is a
     * {@code Map} whose value type went from {@code Queue<Particle>} to {@code QuadParticleGroup}, and
     * because that is a generic argument it is erased: the injector finds the field, the mixin applies,
     * and the only thing that notices is a checkcast at run time -
     * {@code ClassCastException: QuadParticleGroup cannot be cast to Queue}. That crashed the client on
     * the first particle it spawned. {@code particlesToAdd} does still declare
     * {@code Ljava/util/Queue;} here, but keeping three modules on three different fields means three
     * chances to be wrong about one; this counter is the same in all of them and cannot be wrong.</p>
     */
    private static int turtle$admitted;

    @Inject(method = "createParticle", at = @At("HEAD"), cancellable = true)
    private void turtle$createParticle(ParticleOptions effect, double x, double y, double z,
                                       double velocityX, double velocityY, double velocityZ,
                                       CallbackInfoReturnable<Particle> cir) {
        if (!RenderOptimizer.enabled() || effect == null) {
            return;
        }
        ParticleType<?> type = effect.getType();
        if (type == null) {
            return;
        }
        // 26.2 has no shouldAlwaysSpawn() on ParticleType, so the keep-list is explicit here. These are
        // the particles that carry information in a fight: a blast, a totem, a crit, a damage tick, a
        // sweep. They are never filtered and never counted against the budget at any level.
        if (type == ParticleTypes.EXPLOSION_EMITTER
                || type == ParticleTypes.EXPLOSION
                || type == ParticleTypes.POOF
                || type == ParticleTypes.CRIT
                || type == ParticleTypes.ENCHANTED_HIT
                || type == ParticleTypes.DAMAGE_INDICATOR
                || type == ParticleTypes.SWEEP_ATTACK
                || type == ParticleTypes.TOTEM_OF_UNDYING) {
            return;
        }
        Minecraft client = Minecraft.getInstance();
        if (client.player == null) {
            return;
        }
        double dx = x - client.player.getX();
        double dy = y - client.player.getY();
        double dz = z - client.player.getZ();
        if (dx * dx + dy * dy + dz * dz > RenderOptimizer.farDecorationSq()) {
            cir.setReturnValue(null);
            return;
        }
        if (liveParticles() >= RenderOptimizer.decorationBudget()) {
            cir.setReturnValue(null);
            return;
        }
        turtle$admitted++;
    }

    /** How many decorative particles this mod has let through since the count was reset. */
    private static int liveParticles() {
        return turtle$admitted;
    }

    /** Called when the world changes or the engine is cleared; the budget should not carry over. */
    public static void turtle$resetBudget() {
        turtle$admitted = 0;
    }
}
