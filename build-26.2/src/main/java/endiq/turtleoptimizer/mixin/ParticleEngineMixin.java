package endiq.turtleoptimizer.mixin;

import net.minecraft.client.Minecraft;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleEngine;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.particles.ParticleType;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.Queue;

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
     * Particles that have been queued but not yet folded into a render group.
     *
     * <p>This is deliberately the pending queue and not {@code particles}. 26.2 changed
     * {@code particles} from a map of per-render-type {@code Queue<Particle>} to one of
     * {@code QuadParticleGroup}, and because that is only a generic argument the change is invisible to
     * javac and to Mixin: an {@code @Shadow} that still says {@code Queue<Particle>} injects cleanly and
     * then throws {@code ClassCastException: QuadParticleGroup cannot be cast to Queue} on the checkcast
     * the enhanced for loop emits. That crashed the client the first time any particle was spawned.
     * {@code particlesToAdd} is still declared {@code Ljava/util/Queue;} in the class file, so its type
     * is checked rather than assumed.</p>
     */
    @Shadow
    @Final
    private Queue<Particle> particlesToAdd;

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
        }
    }

    /**
     * How many particles are waiting to be combined into a render group.
     *
     * <p>{@code size()} on a {@code Queue} is constant time, and the queue is exactly what a burst of
     * decorative particles fills, so this is the number the budget cares about. It is also the one
     * collection on the engine whose element type is still {@code Particle} on 26.2.</p>
     */
    private int liveParticles() {
        return this.particlesToAdd == null ? 0 : this.particlesToAdd.size();
    }
}
