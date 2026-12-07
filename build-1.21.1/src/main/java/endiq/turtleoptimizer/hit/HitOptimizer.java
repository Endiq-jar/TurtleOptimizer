package endiq.turtleoptimizer.hit;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.decoration.ItemFrameEntity;
import net.minecraft.entity.projectile.ProjectileUtil;
import net.minecraft.util.hit.EntityHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;

import endiq.turtleoptimizer.OptimizerConfig;
import endiq.turtleoptimizer.OptimizerFeature;

/**
 * Hit optimizer: decide what you are pointing at on the button press, not on the last frame.
 *
 * <p>Vanilla only recomputes {@code crosshairTarget} inside {@code GameRenderer#updateTargetedEntity},
 * which runs once per rendered frame. A click is handled in a tick, and several ticks can run between
 * two renders (a frame spike, or a high tick rate). The target therefore can be a frame old, and the
 * classic symptom is a click on an entity registering as a click on the block behind it, or a click on
 * an entity registering as a miss.</p>
 *
 * <p>This reproduces vanilla's own pick, at the same reach and with the same predicate, but executes
 * it at the moment the mouse button goes down. It never looks further than the real reach: the search
 * box and the distance check are both taken from {@code ClientPlayerInteractionManager#getReachDistance},
 * exactly like vanilla's.</p>
 */
public final class HitOptimizer {

    private HitOptimizer() {
    }

    /**
     * Recompute the crosshair target the way {@code GameRenderer#updateTargetedEntity} does, then report
     * the entity (if any) that the click should hit.
     *
     * @return the entity to attack, or {@code null} to leave vanilla's target alone
     */
    public static Entity retarget(ClientPlayerEntity player, float tickDelta) {
        if (!OptimizerConfig.isEnabled(OptimizerFeature.HIT) || player == null) {
            return null;
        }
        MinecraftClient client = MinecraftClient.getInstance();
        if (client.interactionManager == null || player.clientWorld == null) {
            return null;
        }
        // 1.21.1 deleted getReachDistance/hasExtendedReach from the interaction manager: reach is an
        // attribute now, and the player exposes the resolved value directly.
        double reach = player.getEntityInteractionRange();
        if (reach <= 0.0D) {
            return null;
        }
        // Same 3.0 block survival limit vanilla uses, so this can never extend reach.
        boolean limited = reach > 3.0D;
        double effectiveReach = reach;

        Vec3d camera = player.getCameraPosVec(tickDelta);
        Vec3d rotation = player.getRotationVec(1.0F);
        Vec3d end = camera.add(rotation.x * effectiveReach, rotation.y * effectiveReach, rotation.z * effectiveReach);

        // The block the player is already looking at limits the entity search, exactly like vanilla.
        double maxDistance = effectiveReach * effectiveReach;
        HitResult blockHit = player.raycast(effectiveReach, tickDelta, false);
        Box searchBox = player.getBoundingBox()
                .stretch(rotation.multiply(effectiveReach))
                .expand(1.0D, 1.0D, 1.0D);
        EntityHitResult entityHit = ProjectileUtil.raycast(player, camera, end, searchBox,
                candidate -> !candidate.isSpectator() && candidate.canHit(), maxDistance);
        if (entityHit == null) {
            return null;
        }
        if (blockHit != null) {
            maxDistance = blockHit.getPos().squaredDistanceTo(camera);
        }
        double entityDistance = camera.squaredDistanceTo(entityHit.getPos());
        if (limited && entityDistance > 9.0D) {
            return null;
        }
        if (entityDistance >= maxDistance && blockHit != null) {
            return null;
        }
        Entity target = entityHit.getEntity();
        // Write the fresh pick back so the rest of the vanilla attack path agrees with this decision.
        client.crosshairTarget = entityHit;
        client.targetedEntity = target instanceof LivingEntity || target instanceof ItemFrameEntity ? target : null;
        OptimizerConfig.debug("re-targeted the click to {}", target);
        return target;
    }
}
