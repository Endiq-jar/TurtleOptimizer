package endiq.turtleoptimizer.projectile;

import net.minecraft.entity.FlyingItemEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;

/**
 * A predicted item projectile: ender pearl, snowball, egg, experience bottle, splash or lingering
 * potion. Vanilla draws all of these with {@code FlyingItemEntityRenderer}, so implementing
 * {@link FlyingItemEntity} lets the mod reuse that renderer unchanged.
 */
public class ClientItemProjectile extends AbstractPredictedProjectile implements FlyingItemEntity {

    private final ItemStack stack;
    private boolean landingPlayed;

    public ClientItemProjectile(ProjectileKind kind, World world, Vec3d position, Vec3d velocity,
                                ItemStack stack) {
        super(kind, world, position, velocity);
        this.stack = stack == null ? ItemStack.EMPTY : stack;
    }

    /** Satisfies both {@code FlyingItemEntity#getStack} and the abstract method on the base class. */
    @Override
    public ItemStack getStack() {
        return this.stack;
    }

    /**
     * A pearl bursts into portal particles the moment it lands, and that moment is decided by the
     * server. Playing the same burst locally when the prediction reaches the same distance means the
     * teleport lands with no visual delay at all.
     */
    @Override
    public void tick() {
        super.tick();
        if (this.getKind() != ProjectileKind.ENDER_PEARL || this.landingPlayed || this.predictionAge < 2) {
            return;
        }
        Vec3d landing = ProjectilePredictor.predictPearlDestination(
                (net.minecraft.client.world.ClientWorld) this.world, this.getOrigin(), this.getVelocity());
        if (landing == null || this.squaredDistanceTo(landing) > 1.0D) {
            return;
        }
        this.landingPlayed = true;
        for (int i = 0; i < 32; i++) {
            this.world.addParticle(ParticleTypes.PORTAL,
                    this.getX(), this.getY() + this.random.nextDouble() * 2.0D, this.getZ(),
                    this.random.nextGaussian(), 0.0D, this.random.nextGaussian());
        }
    }
}
