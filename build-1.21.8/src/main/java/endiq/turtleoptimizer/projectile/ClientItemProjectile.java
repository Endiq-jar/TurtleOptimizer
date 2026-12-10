package endiq.turtleoptimizer.projectile;

import net.minecraft.client.world.ClientWorld;
import net.minecraft.entity.FlyingItemEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;

import endiq.turtleoptimizer.potion.PotionOptimizer;
import endiq.turtleoptimizer.projectile.XpBottleOptimizer;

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
        if (this.landingPlayed || this.predictionAge < 2 || !(this.getWorld() instanceof ClientWorld clientWorld)) {
            return;
        }
        // Pearls, bottles and potions all do their thing on the server the tick they stop flying. The
        // prediction knows where that is, so the effect can be played on the exact tick it arrives there.
        if (this.getKind() == ProjectileKind.ENDER_PEARL) {
            this.playLanding(clientWorld, ProjectilePredictor.predictPearlDestination(
                    clientWorld, this.getOrigin(), this.getVelocity()));
        } else if (this.getKind() == ProjectileKind.EXPERIENCE_BOTTLE) {
            this.playLanding(clientWorld, ProjectilePredictor.predictLanding(
                    clientWorld, this.getOrigin(), this.getVelocity(), this.getKind()));
        } else if (this.getKind() == ProjectileKind.SPLASH_POTION
                || this.getKind() == ProjectileKind.LINGERING_POTION) {
            this.playLanding(clientWorld, ProjectilePredictor.predictLanding(
                    clientWorld, this.getOrigin(), this.getVelocity(), this.getKind()));
        }
    }

    /**
     * Play the effect for a projectile that has reached its predicted landing point, exactly once.
     *
     * @param landing where the flight ends, or {@code null} when the prediction hit nothing
     */
    private void playLanding(ClientWorld clientWorld, Vec3d landing) {
        if (landing == null || this.squaredDistanceTo(landing) > 1.0D) {
            return;
        }
        this.landingPlayed = true;
        if (this.getKind() == ProjectileKind.EXPERIENCE_BOTTLE) {
            XpBottleOptimizer.playLanding(clientWorld, landing);
            return;
        }
        if (this.getKind() == ProjectileKind.SPLASH_POTION
                || this.getKind() == ProjectileKind.LINGERING_POTION) {
            PotionOptimizer.playSplash(clientWorld, landing, this.stack);
            return;
        }
        // Pearl: the same portal burst ClientPlayNetworkHandler plays when the server confirms it.
        for (int i = 0; i < 32; i++) {
            // getWorld() on a projectile returns World, which has no addParticle at all; the client
            // world does. ParticleTypes.PORTAL is a ParticleType on 1.21.8, so getEffect() converts it
            // to the ParticleEffect that addParticle takes.
            ((ClientWorld) this.getWorld()).addParticle(this.getX(),
                    this.getY() + this.random.nextDouble() * 2.0D, this.getZ(),
                    this.random.nextGaussian(), 0.0D, this.random.nextGaussian(),
                    ParticleTypes.PORTAL.getEffect());
        }
    }
}
