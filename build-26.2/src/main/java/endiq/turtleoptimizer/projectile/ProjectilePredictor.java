package endiq.turtleoptimizer.projectile;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.level.ClipContext;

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
    public static Vec3 predictLanding(ClientLevel world, Vec3 start, Vec3 velocity, ProjectileKind kind) {
        if (world == null || start == null || velocity == null) {
            return null;
        }
        Vec3 position = start;
        Vec3 movement = velocity;
        for (int step = 0; step < MAX_STEPS; step++) {
            Vec3 next = position.add(movement);
            if (!world.isEmptyBlock(BlockPos.containing(next))) {
                // Report the face we would have crossed rather than the block centre.
                return raycast(world, position, next);
            }
            movement = movement.multiply(kind.drag(), kind.drag(), kind.drag());
            movement = new Vec3(movement.x, movement.y - kind.gravity(), movement.z);
            position = next;
        }
        return null;
    }

    /**
     * A pearl teleports its owner onto the block it hits, so the destination is the block face the pearl
     * crossed. Returns {@code null} when nothing solid is in the flight path.
     */
    public static Vec3 predictPearlDestination(ClientLevel world, Vec3 start, Vec3 velocity) {
        Vec3 landing = predictLanding(world, start, velocity, ProjectileKind.ENDER_PEARL);
        if (landing == null) {
            return null;
        }
        // Vanilla teleports to the pearl's position, which is one block face away from the block it hit.
        Vec3 direction = velocity.normalize();
        return landing.subtract(direction.multiply(0.25D, 0.25D, 0.25D));
    }

    /**
     * The raycast that finds the exact face a segment crosses. A null entity is accepted by the shape
     * context, which is all a projectile needs for collision shapes.
     */
    private static Vec3 raycast(ClientLevel world, Vec3 from, Vec3 to) {
        // 26.2 renamed the raycast to clip() and the enums to Block/Fluid; CollisionContext lives in
        // world.phys.shapes. absent() is the explicit "no entity" shape context, which is all a
        // projectile needs.
        return world.clip(new ClipContext(from, to, ClipContext.Block.COLLIDER,
                ClipContext.Fluid.NONE, net.minecraft.world.phys.shapes.CollisionContext.absent())).getLocation();
    }
}
