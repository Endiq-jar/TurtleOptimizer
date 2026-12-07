package endiq.turtleoptimizer.projectile;

import net.minecraft.client.world.ClientWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;

/**
 * Walks a projectile forward through the same integration the entity uses and reports where it will
 * stop. Used to know where a pearl is going to land before the server tells us, so the swing and any
 * follow-up input can start locally.
 */
public final class ProjectilePredictor {

    /** The server stops a projectile after this many ticks; mirrors the entity's own cap. */
    private static final int MAX_STEPS = 200;

    private ProjectilePredictor() {
    }

    /**
     * Simulate a throw and return the point where it hits a solid block, or {@code null} when it would
     * fly past everything we can see (a hit entity, the void, or the end of the simulation).
     */
    public static Vec3d predictLanding(ClientWorld world, Vec3d start, Vec3d velocity, ProjectileKind kind) {
        if (world == null || start == null || velocity == null) {
            return null;
        }
        Vec3d position = start;
        Vec3d movement = velocity;
        for (int step = 0; step < MAX_STEPS; step++) {
            Vec3d next = position.add(movement);
            if (!world.isAir(BlockPos.ofFloored(next))) {
                // Report the face we would have crossed rather than the block centre.
                return raycast(world, position, next);
            }
            movement = movement.multiply(kind.drag());
            movement = new Vec3d(movement.x, movement.y - kind.gravity(), movement.z);
            position = next;
        }
        return null;
    }

    /**
     * A pearl teleports its owner onto the block it hits, so the destination is the block face the pearl
     * crossed. Returns {@code null} when nothing solid is in the flight path.
     */
    public static Vec3d predictPearlDestination(ClientWorld world, Vec3d start, Vec3d velocity) {
        Vec3d landing = predictLanding(world, start, velocity, ProjectileKind.ENDER_PEARL);
        if (landing == null) {
            return null;
        }
        // Vanilla teleports to the pearl's position, which is one block face away from the block it hit.
        Vec3d direction = velocity.normalize();
        return landing.subtract(direction.multiply(0.25D));
    }

    /**
     * The raycast that finds the exact face a segment crosses. A null entity is accepted by the shape
     * context, which is all a projectile needs for collision shapes.
     */
    private static Vec3d raycast(ClientWorld world, Vec3d from, Vec3d to) {
        // 1.21.1 overloads RaycastContext with an Entity and with a ShapeContext, so passing a bare
        // null is ambiguous. ShapeContext.absent() is the explicit "no entity" form.
        return world.raycast(new RaycastContext(from, to, RaycastContext.ShapeType.COLLIDER,
                RaycastContext.FluidHandling.NONE, net.minecraft.block.ShapeContext.absent())).getPos();
    }
}
