package endiq.turtleoptimizer.mixin;

import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleManager;
import net.minecraft.client.particle.ParticleTextureSheet;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

import java.util.Map;
import java.util.Queue;

import endiq.turtleoptimizer.render.ParticleCounts;

/**
 * Exposes the particle manager's live particle map so the budget can be measured.
 *
 * <p>{@code particles} is private and there is no public count getter in 1.19.2, but the map is the
 * authoritative source - summing it cannot drift the way a mirrored counter would.</p>
 */
@Mixin(ParticleManager.class)
public interface ParticleManagerAccessorMixin extends ParticleCounts.Accessor {

    @Override
    @Accessor("particles")
    Map<ParticleTextureSheet, Queue<Particle>> turtle$particles();
}
