package endiq.turtleoptimizer.projectile;

import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.entity.projectile.FireworkRocketEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;

import endiq.turtleoptimizer.OptimizerConfig;
import endiq.turtleoptimizer.OptimizerFeature;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

/**
 * Firework optimizer: the elytra boost starts the moment you use the rocket.
 *
 * <p>{@code FireworkRocketItem#use} builds the rocket inside {@code if (!world.isClientSide)}, so nothing
 * exists on the client until the spawn packet arrives. For a firework that is unusually noticeable: the
 * whole point of the item is the instant velocity change, so on a laggy connection you click, nothing
 * happens, and then you are yanked forward a ping later.</p>
 *
 * <p>Unlike the other projectiles this one is not a free-flying prediction. A rocket attached to a
 * gliding player is a client-visible entity with a lifetime the server controls, so the safest thing is
 * to spawn the real vanilla entity locally and let it be a ghost that the server's own spawn replaces.
 * The existing adoption code in {@link ProjectileManager} already folds the real one into it, so the
 * rocket does not double up or restart.</p>
 */
public final class FireworkOptimizer {

    /**
     * Rockets this client spawned itself, kept so the server's own spawn for the same use can replace
     * them instead of leaving two rockets boosting the player.
     */
    private static final List<FireworkRocketEntity> LOCAL_ROCKETS = new ArrayList<>();

    /** Two rockets further apart than this are not the same use. */
    private static final double MATCH_DISTANCE_SQ = 64.0D;

    private FireworkOptimizer() {
    }

    /**
     * Spawn the rocket locally if the player is gliding with a firework in hand.
     *
     * <p>Mirrors the guard in {@code FireworkRocketItem#use}: the item only does anything while
     * fall flying, so this cannot create a rocket the server would not also create.</p>
     */
    public static void onItemUsed(LocalPlayer player, ItemStack stack) {
        if (!OptimizerConfig.isEnabled(OptimizerFeature.FIREWORK) || player == null || stack == null) {
            return;
        }
        if (!stack.is(Items.FIREWORK_ROCKET) || !player.isFallFlying()) {
            return;
        }
        ClientLevel world = (ClientLevel) player.level();
        if (world == null) {
            return;
        }
        // The exact vanilla construction, so the rocket's flight, boost and lifetime are the real ones.
        FireworkRocketEntity rocket = new FireworkRocketEntity(world, stack.copy(), player);
        // Before it is used as a key or added: hashCode() reads the id.
        rocket.setId(assignPredictedId(world));
        world.addEntity(rocket);
        LOCAL_ROCKETS.add(rocket);
        OptimizerConfig.debug("spawned the elytra rocket locally");
    }

    /**
     * The server spawned a rocket. When this client already made one for the same use, the local copy is
     * dropped so the two do not both boost the player.
     *
     * @param serverRocket the entity the server just spawned
     */
    public static void adoptServerRocket(FireworkRocketEntity serverRocket) {
        if (serverRocket == null || LOCAL_ROCKETS.isEmpty()) {
            return;
        }
        FireworkRocketEntity best = null;
        double bestDistance = MATCH_DISTANCE_SQ;
        for (FireworkRocketEntity local : LOCAL_ROCKETS) {
            if (local == serverRocket || local.isRemoved()) {
                continue;
            }
            double distance = local.distanceToSqr(serverRocket);
            if (distance < bestDistance) {
                bestDistance = distance;
                best = local;
            }
        }
        if (best == null) {
            return;
        }
        // Keep the rocket exactly where it is visually; the server's copy is authoritative from here.
        serverRocket.setPos(best.getX(), best.getY(), best.getZ());
        serverRocket.setDeltaMovement(best.getDeltaMovement());
        LOCAL_ROCKETS.remove(best);
        best.discard();
        OptimizerConfig.debug("server rocket replaced the local one");
    }

    /** Drop rockets whose entity is gone, so the list cannot grow. Called once per client tick. */
    public static void tick() {
        if (LOCAL_ROCKETS.isEmpty()) {
            return;
        }
        Iterator<FireworkRocketEntity> iterator = LOCAL_ROCKETS.iterator();
        while (iterator.hasNext()) {
            FireworkRocketEntity rocket = iterator.next();
            if (rocket.isRemoved()) {
                iterator.remove();
            }
        }
    }

    public static void reset() {
        LOCAL_ROCKETS.clear();
    }

    /**
     * Gives a predicted entity an id before it enters the level.
     *
     * <p>{@code ClientLevel.addEntity} calls {@code getId()}, and {@code Entity.getId()} throws
     * {@code IllegalStateException: Tried to access entity ID before ID assignment} when the entity was
     * never given one. Entities spawned from a server packet get their id from the packet; one built
     * locally has to be given one first.</p>
     *
     * <p>Negative ids keep these clear of anything vanilla allocates, and the level is asked whether the
     * candidate is already taken so a long session cannot collide with itself.</p>
     */
    private static int assignPredictedId(Level world) {
        int candidate = -2_000_000_000;
        while (world instanceof net.minecraft.client.multiplayer.ClientLevel clientLevel
                && clientLevel.getEntity(candidate) != null && candidate < -1) {
            candidate++;
        }
        return candidate;
    }
}
