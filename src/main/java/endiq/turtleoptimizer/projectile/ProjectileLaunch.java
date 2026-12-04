package endiq.turtleoptimizer.projectile;

import net.minecraft.entity.Entity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.math.random.Random;

/**
 * Replicates {@code ProjectileEntity#setVelocity(Entity shooter, float pitch, float yaw, float roll,
 * float speed, float divergence)} exactly, so a predicted projectile leaves the hand on the same
 * vector the server computes a moment later.
 *
 * <p>The launch point is the owner's eye height minus 0.1, which is where
 * {@code ThrownEntity(type, owner, world)} puts every thrown entity, and where
 * {@code PersistentProjectileEntity} puts arrows and tridents as well.</p>
 */
public final class ProjectileLaunch {

    /** Vanilla's per-axis spread for a player throw ({@code 0.0172275 * divergence}). */
    private static final double DIVERGENCE = 0.0172275D;

    /**
     * The server's own randomness is not shared with the client, so the small divergence cone cannot
     * be reproduced exactly. At 0.017 blocks per axis it is far below what you can see.
     */
    private static final Random JITTER = Random.create();

    private ProjectileLaunch() {
    }

    /** Eye height the server spawns thrown projectiles at. */
    public static Vec3d spawnPosition(Entity shooter) {
        return new Vec3d(shooter.getX(), shooter.getEyeY() - 0.1D, shooter.getZ());
    }

    /** The direction vector vanilla builds from pitch and yaw, before divergence and speed. */
    public static Vec3d direction(float pitch, float yaw, float roll) {
        float cosPitch = MathHelper.cos(pitch * (float) (Math.PI / 180.0));
        float x = -MathHelper.sin(yaw * (float) (Math.PI / 180.0)) * cosPitch;
        float y = -MathHelper.sin((pitch + roll) * (float) (Math.PI / 180.0));
        float z = MathHelper.cos(yaw * (float) (Math.PI / 180.0)) * cosPitch;
        return new Vec3d(x, y, z);
    }

    /**
     * The velocity the server assigns on the first tick, including the shooter's own movement (but not
     * their fall speed while they are standing on the ground, exactly like vanilla).
     */
    public static Vec3d velocity(Entity shooter, float pitch, float yaw, float roll, double speed) {
        Vec3d direction = direction(pitch, yaw, roll).normalize();
        Vec3d jitter = new Vec3d(
                JITTER.nextTriangular(0.0D, DIVERGENCE),
                JITTER.nextTriangular(0.0D, DIVERGENCE),
                JITTER.nextTriangular(0.0D, DIVERGENCE));
        Vec3d launch = direction.add(jitter).multiply(speed);
        Vec3d own = shooter.getVelocity();
        double ownY = shooter.isOnGround() ? 0.0D : own.y;
        return launch.add(own.x, ownY, own.z);
    }

    /** Convenience for a player throwing at their current look direction. */
    public static Vec3d velocityFor(Entity shooter, ProjectileKind kind, double speed) {
        return velocity(shooter, shooter.getPitch(), shooter.getYaw(), (float) kind.roll(), speed);
    }

    /** Bow pull progress, identical to {@code BowItem#getPullProgress}. */
    public static float pullProgress(int useTicks) {
        float f = (float) useTicks / 20.0F;
        f = (f * f + f * 2.0F) / 3.0F;
        return f > 1.0F ? 1.0F : f;
    }
}
