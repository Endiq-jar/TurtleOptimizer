package walksy.optimizer.mixin;

import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleManager;
import net.minecraft.particle.ParticleEffect;
import net.minecraft.particle.ParticleTypes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import static walksy.optimizer.WalksyCrystalOptimizer.getOptimizer;

@Mixin(ParticleManager.class)
abstract class ParticleManagerMixin {
    @Inject(method = "addParticle(Lnet/minecraft/particle/ParticleEffect;DDDDDD)Lnet/minecraft/client/particle/Particle;",
            at = @At("HEAD"), cancellable = true)
    private void skipExplosion(ParticleEffect effect, double x, double y, double z, double vx, double vy, double vz,
                               CallbackInfoReturnable<Particle> cir) {
        if ((effect.getType() == ParticleTypes.EXPLOSION || effect.getType() == ParticleTypes.EXPLOSION_EMITTER)
                && getOptimizer().config.hideExplosionParticles()) cir.setReturnValue(null);
    }
}
