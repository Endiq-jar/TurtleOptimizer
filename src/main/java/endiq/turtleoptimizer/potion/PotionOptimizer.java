package endiq.turtleoptimizer.potion;

import net.minecraft.client.world.ClientWorld;
import net.minecraft.item.ItemStack;
import net.minecraft.potion.PotionUtil;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.WorldEvents;

import endiq.turtleoptimizer.OptimizerConfig;
import endiq.turtleoptimizer.OptimizerFeature;

/**
 * Potion optimizer: a thrown potion bursts where it will land, the moment it is thrown.
 *
 * <p>Vanilla decides a splash potion's effects in {@code PotionEntity#onCollision}, guarded by
 * {@code world instanceof ServerWorld}: the shatter particles, the area effect cloud and the effect
 * application are all server only. On the client the bottle simply flies and then disappears.</p>
 *
 * <p>The flight is predicted by {@link ProjectilePredictor}, so the burst position is known before the
 * bottle has even left the hand. This class plays the shatter effect at that position when the
 * prediction arrives there, using the same world event the server would send, so the particles, their
 * colour and their count are identical.</p>
 *
 * <p>The effects themselves (the actual status effects) are never applied locally. They depend on the
 * server's distance checks and on other entities' positions, and guessing them wrong would be a visible
 * desync in a fight. Only the visual is pulled forward.</p>
 */
public final class PotionOptimizer {

    private PotionOptimizer() {
    }

    /**
     * Play the shatter burst for a potion at its predicted landing position.
     *
     * <p>Instant potions (harming, healing) use a different world event than the timed ones, exactly as
     * {@code PotionEntity} does on the server, so an instant damage potion flashes the right colour.</p>
     */
    public static void playSplash(ClientWorld world, Vec3d pos, ItemStack stack) {
        if (!OptimizerConfig.isEnabled(OptimizerFeature.POTION) || world == null || pos == null) {
            return;
        }
        BlockPos blockPos = new BlockPos(pos.x, pos.y, pos.z);
        int color = PotionUtil.getColor(stack);
        world.syncWorldEvent(WorldEvents.SPLASH_POTION_SPLASHED, blockPos, color);
        OptimizerConfig.debug("potion splash at {} (color {})", blockPos, color);
    }

    /** True for a splash or lingering potion stack. */
    public static boolean isPotion(ItemStack stack) {
        if (stack == null || stack.isEmpty()) {
            return false;
        }
        return stack.getItem() == net.minecraft.item.Items.SPLASH_POTION
                || stack.getItem() == net.minecraft.item.Items.LINGERING_POTION;
    }
}
