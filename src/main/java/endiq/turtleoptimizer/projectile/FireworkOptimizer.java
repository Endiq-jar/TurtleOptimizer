package endiq.turtleoptimizer.projectile;

import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.entity.projectile.FireworkRocketEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;

import endiq.turtleoptimizer.OptimizerConfig;
import endiq.turtleoptimizer.OptimizerFeature;

/**
 * Firework optimizer: the elytra boost starts the moment you use the rocket.
 *
 * <p>{@code FireworkRocketItem#use} builds the rocket inside {@code if (!world.isClient)}, so nothing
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

    private FireworkOptimizer() {
    }

    /**
     * Spawn the rocket locally if the player is gliding with a firework in hand.
     *
     * <p>Mirrors the guard in {@code FireworkRocketItem#use}: the item only does anything while
     * fall flying, so this cannot create a rocket the server would not also create.</p>
     */
    public static void onItemUsed(ClientPlayerEntity player, ItemStack stack) {
        if (!OptimizerConfig.isEnabled(OptimizerFeature.FIREWORK) || player == null || stack == null) {
            return;
        }
        if (!stack.isOf(Items.FIREWORK_ROCKET) || !player.isFallFlying()) {
            return;
        }
        ClientWorld world = player.clientWorld;
        if (world == null) {
            return;
        }
        // The exact vanilla construction, so the rocket's flight, boost and lifetime are the real ones.
        FireworkRocketEntity rocket = new FireworkRocketEntity(world, stack, player);
        world.addEntity(rocket.getId(), rocket);
        OptimizerConfig.debug("spawned the elytra rocket locally");
    }
}
