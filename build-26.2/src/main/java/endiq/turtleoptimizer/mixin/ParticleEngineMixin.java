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

import java.util.Map;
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

    @Shadow
    @Final
    private Map<ParticleRenderType, Queue<Particle>> particles;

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
     * Total live particles across every render type.
     *
     * <p>One map holds a queue per render type, of which there are a fixed handful, and each
     * {@code size()} is constant time. Reading it is cheaper and more reliable than a mirrored counter
     * that could drift when the world changes or particles are cleared.</p>
     */
    private int liveParticles() {
        if (this.particles == null || this.particles.isEmpty()) {
            return 0;
        }
        int total = 0;
        for (Queue<Particle> queue : this.particles.values()) {
            if (queue != null) {
                total += queue.size();
            }
        }
        return total;
    }
}
