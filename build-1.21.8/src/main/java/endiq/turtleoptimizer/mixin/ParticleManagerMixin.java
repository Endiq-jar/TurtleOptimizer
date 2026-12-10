package endiq.turtleoptimizer.mixin;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleManager;
import net.minecraft.client.particle.ParticleTextureSheet;
import net.minecraft.particle.ParticleEffect;
import net.minecraft.particle.ParticleType;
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
 * <p>{@code createParticle} is the single point every particle type goes through, so cancelling here costs
 * nothing beyond the decision itself - the factory is never invoked, no {@link Particle} object is
 * constructed, and nothing is queued for a tick or a geometry rebuild. Hooking the render path instead
 * would be too late.</p>
 *
 * <p>The live count is read straight out of this class's own {@code particles} field. That keeps the
 * whole optimisation inside one mixin: there is no reflective accessor, no cast that could fail at
 * runtime, and no counter in the mod that could drift out of step with the manager.</p>
 */
@Mixin(ParticleManager.class)
public class ParticleManagerMixin {

    @Shadow
    @Final
    private Map<ParticleTextureSheet, Queue<Particle>> particles;

    @Inject(method = "createParticle", at = @At("HEAD"), cancellable = true)
    private void turtle$createParticle(ParticleEffect effect, double x, double y, double z,
                                       double velocityX, double velocityY, double velocityZ,
                                       CallbackInfoReturnable<Particle> cir) {
        if (!RenderOptimizer.enabled()) {
            return;
        }
        if (effect == null) {
            return;
        }
        ParticleType<?> type = effect.getType();
        if (type == null) {
            return;
        }
        if (type.shouldAlwaysSpawn()) {
            // Explosions, totems, crits, damage and sweep indicators: never filtered, never budgeted.
            return;
        }
        MinecraftClient client = MinecraftClient.getInstance();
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
     * Total live particles across every texture sheet.
     *
     * <p>One map holds a queue per sheet, of which there are a fixed handful, and each {@code size()} is
     * constant time. Reading it is cheaper and more reliable than a mirrored counter.</p>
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
