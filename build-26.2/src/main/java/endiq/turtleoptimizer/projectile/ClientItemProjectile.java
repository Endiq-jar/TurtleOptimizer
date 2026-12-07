package endiq.turtleoptimizer.projectile;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.entity.projectile.ItemSupplier;
import net.minecraft.world.item.ItemStack;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.level.Level;

import endiq.turtleoptimizer.potion.PotionOptimizer;
import endiq.turtleoptimizer.projectile.XpBottleOptimizer;

/**
 * A predicted item projectile: ender pearl, snowball, egg, experience bottle, splash or lingering
 * potion. Vanilla draws all of these with {@code FlyingItemEntityRenderer}, so implementing
 * {@link ItemSupplier} lets the mod reuse that renderer unchanged.
 */
public class ClientItemProjectile extends AbstractPredictedProjectile implements ItemSupplier {

    private final ItemStack stack;
    private boolean landingPlayed;

    public ClientItemProjectile(ProjectileKind kind, Level world, Vec3 position, Vec3 velocity,
                                ItemStack stack) {
        super(kind, world, position, velocity);
        this.stack = stack == null ? ItemStack.EMPTY : stack;
    }

    /** Satisfies both {@code ItemSupplier#getStack} and the abstract method on the base class. */
    @Override
    public ItemStack getItem() {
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
        if (this.landingPlayed || this.predictionAge < 2 || !(this.level() instanceof ClientLevel clientLevel)) {
            return;
        }
        // Pearls, bottles and potions all do their thing on the server the tick they stop flying. The
        // prediction knows where that is, so the effect can be played on the exact tick it arrives there.
        if (this.getKind() == ProjectileKind.ENDER_PEARL) {
            this.playLanding(clientLevel, ProjectilePredictor.predictPearlDestination(
                    clientLevel, this.getOrigin(), this.getDeltaMovement()));
        } else if (this.getKind() == ProjectileKind.EXPERIENCE_BOTTLE) {
            this.playLanding(clientLevel, ProjectilePredictor.predictLanding(
                    clientLevel, this.getOrigin(), this.getDeltaMovement(), this.getKind()));
        } else if (this.getKind() == ProjectileKind.SPLASH_POTION
                || this.getKind() == ProjectileKind.LINGERING_POTION) {
            this.playLanding(clientLevel, ProjectilePredictor.predictLanding(
                    clientLevel, this.getOrigin(), this.getDeltaMovement(), this.getKind()));
        }
    }

    /**
     * Play the effect for a projectile that has reached its predicted landing point, exactly once.
     *
     * @param landing where the flight ends, or {@code null} when the prediction hit nothing
     */
    private void playLanding(ClientLevel clientLevel, Vec3 landing) {
        if (landing == null || this.squaredDistanceTo(landing) > 1.0D) {
            return;
        }
        this.landingPlayed = true;
        if (this.getKind() == ProjectileKind.EXPERIENCE_BOTTLE) {
            XpBottleOptimizer.playLanding(clientLevel, landing);
            return;
        }
        if (this.getKind() == ProjectileKind.SPLASH_POTION
                || this.getKind() == ProjectileKind.LINGERING_POTION) {
            PotionOptimizer.playSplash(clientLevel, landing, this.stack);
            return;
        }
        // Pearl: the same portal burst ClientPacketListener plays when the server confirms it.
        for (int i = 0; i < 32; i++) {
            this.level().addParticle(ParticleTypes.PORTAL,
                    this.getX(), this.getY() + this.random.nextDouble() * 2.0D, this.getZ(),
                    this.random.nextGaussian(), 0.0D, this.random.nextGaussian());
        }
    }
}
