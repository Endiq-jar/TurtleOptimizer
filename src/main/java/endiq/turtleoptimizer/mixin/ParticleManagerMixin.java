package endiq.turtleoptimizer.mixin;

import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleManager;
import net.minecraft.particle.ParticleEffect;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import endiq.turtleoptimizer.render.RenderOptimizer;

/**
 * Drops decorative particles before they are ever allocated.
 *
 * <p>{@code createParticle} is the single point every particle type goes through, so cancelling here costs
 * nothing beyond the decision itself - the factory is never invoked, no {@link Particle} object is
 * constructed, and nothing is queued for a tick or a geometry rebuild. Hooking the render path instead
 * would be too late: the particle would already have been allocated and ticked.</p>
 *
 * <p>Only particles the game does not consider essential are candidates; see {@link RenderOptimizer}.</p>
 */
@Mixin(ParticleManager.class)
public class ParticleManagerMixin {

    @Inject(method = "createParticle", at = @At("HEAD"), cancellable = true)
    private void turtle$createParticle(ParticleEffect effect, double x, double y, double z,
                                       double velocityX, double velocityY, double velocityZ,
                                       CallbackInfoReturnable<Particle> cir) {
        if (!RenderOptimizer.allowParticle(effect, x, y, z)) {
            cir.setReturnValue(null);
        }
    }
}
