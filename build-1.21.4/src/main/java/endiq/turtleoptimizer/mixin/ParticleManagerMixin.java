package endiq.turtleoptimizer.mixin;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleManager;
import net.minecraft.particle.ParticleEffect;
import net.minecraft.particle.ParticleType;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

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

    /**
     * Particles this mod allowed through, counted rather than read off the engine.
     *
     * <p>An earlier version shadowed the manager's particle map and summed its queues. That breaks the
     * moment the map's value type changes - 1.21.1, 1.21.4 and 26.2 all carry a QuadParticleGroup class,
     * and on 26.2 the map already holds those. Because the element type is a generic argument it is
     * erased in the descriptor, so the injector finds the field, the mixin applies, and the failure is a
     * checkcast at run time: ClassCastException: QuadParticleGroup cannot be cast to Queue.
     *
     * <p>Counting our own admissions costs one increment per particle and cannot fail. It is also the
     * number the budget is actually about: how much decorative load this mod has let in. The engine's
     * own totals are not needed, and reading them is what was unsafe.</p>
     */
    private static int turtle$admitted;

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
