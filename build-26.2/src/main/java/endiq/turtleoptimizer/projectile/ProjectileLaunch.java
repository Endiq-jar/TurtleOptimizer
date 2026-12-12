package endiq.turtleoptimizer.projectile;

import net.minecraft.world.entity.Entity;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.minecraft.util.RandomSource;

/**
 * Replicates {@code Projectile#setDeltaMovement(Entity shooter, float pitch, float yaw, float roll,
 * float speed, float divergence)} exactly, so a predicted projectile leaves the hand on the same
 * vector the server computes a moment later.
 *
 * <p>The launch point is the owner's eye height minus 0.1, which is where
 * {@code ThrowableProjectile(type, owner, world)} puts every thrown entity, and where
 * {@code AbstractArrow} puts arrows and tridents as well.</p>
 */
public final class ProjectileLaunch {

    /** Vanilla's per-axis spread for a player throw ({@code 0.0172275 * divergence}). */
    private static final double DIVERGENCE = 0.0172275D;

    /**
     * The server's own randomness is not shared with the client, so the small divergence cone cannot
     * be reproduced exactly. At 0.017 blocks per axis it is far below what you can see.
     */
    private static final RandomSource JITTER = RandomSource.create();

    private ProjectileLaunch() {
    }

    /** Eye height the server spawns thrown projectiles at. */
    public static Vec3 spawnPosition(Entity shooter) {
        return new Vec3(shooter.getX(), shooter.getEyeY() - 0.1D, shooter.getZ());
    }

    /** The direction vector vanilla builds from pitch and yaw, before divergence and speed. */
    public static Vec3 direction(float pitch, float yaw, float roll) {
        float cosPitch = Mth.cos(pitch * (float) (Math.PI / 180.0));
        float x = -Mth.sin(yaw * (float) (Math.PI / 180.0)) * cosPitch;
        float y = -Mth.sin((pitch + roll) * (float) (Math.PI / 180.0));
        float z = Mth.cos(yaw * (float) (Math.PI / 180.0)) * cosPitch;
        return new Vec3(x, y, z);
    }

    /**
     * Vanilla's triangular-distribution spread: one uniform sample with the mean of two others
     * subtracted, which clusters near zero the way real throws do.
     *
     * <p>26.2 changed the random source API and this mod only needs the distribution, not the exact
     * method name, so the formula is written out. It is the same arithmetic the game uses.</p>
     */
    private static double triangular(RandomSource random, double spread) {
        return (random.nextDouble() - random.nextDouble()) * spread;
    }

    /**
     * The velocity the server assigns on the first tick, including the shooter's own movement (but not
     * their fall speed while they are standing on the ground, exactly like vanilla).
     */
    public static Vec3 velocity(Entity shooter, float pitch, float yaw, float roll, double speed) {
        Vec3 direction = direction(pitch, yaw, roll).normalize();
        Vec3 jitter = new Vec3(
                triangular(JITTER, DIVERGENCE),
                triangular(JITTER, DIVERGENCE),
                triangular(JITTER, DIVERGENCE));
        Vec3 launch = direction.add(jitter).multiply(speed, speed, speed);
        Vec3 own = shooter.getDeltaMovement();
        double ownY = shooter.onGround() ? 0.0D : own.y;
        return launch.add(own.x, ownY, own.z);
    }

    /** Convenience for a player throwing at their current look direction. */
    public static Vec3 velocityFor(Entity shooter, ProjectileKind kind, double speed) {
        return velocity(shooter, shooter.getXRot(), shooter.getYRot(), (float) kind.roll(), speed);
    }

    /** Bow pull progress, identical to {@code BowItem#getPullProgress}. */
    public static float pullProgress(int useTicks) {
        float f = (float) useTicks / 20.0F;
        f = (f * f + f * 2.0F) / 3.0F;
        return f > 1.0F ? 1.0F : f;
    }
}
