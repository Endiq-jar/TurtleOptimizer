package endiq.turtleoptimizer.projectile;

import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.potion.PotionUtil;
import net.minecraft.potion.Potions;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.WorldEvents;

import endiq.turtleoptimizer.OptimizerConfig;
import endiq.turtleoptimizer.OptimizerFeature;

/**
 * Experience bottle optimizer: the bottle flies, lands and glows the instant you throw it.
 *
 * <p>The flight itself is handled by {@link ProjectileManager} like every other thrown item. What is
 * special about a bottle is the landing: vanilla only spawns the orbs and plays the splash on the
 * server, so on a laggy connection the bottle visibly reaches the ground, then nothing happens for a
 * ping, then the green burst appears.</p>
 *
 * <p>Because the landing position is already predicted by {@link ProjectilePredictor}, the burst can be
 * played at that exact spot at the exact tick the prediction arrives there. The splash is triggered
 * through the same world event the server sends, so the particle count and colour are identical.</p>
 */
public final class XpBottleOptimizer {

    private XpBottleOptimizer() {
    }

    /**
     * Play the bottle's splash where the prediction will land.
     *
     * <p>Vanilla's client code path for {@code WorldEvents.SPLASH_POTION_SPLASHED} with the water colour
     * is exactly this call, so the result is indistinguishable from the server's own effect.</p>
     */
    public static void playLanding(ClientWorld world, Vec3d pos) {
        if (!OptimizerConfig.isEnabled(OptimizerFeature.XP_BOTTLE) || world == null || pos == null) {
            return;
        }
        BlockPos blockPos = new BlockPos(pos.x, pos.y, pos.z);
        world.syncWorldEvent(WorldEvents.SPLASH_POTION_SPLASHED, blockPos, PotionUtil.getColor(Potions.WATER));
        OptimizerConfig.debug("xp bottle splash at {}", blockPos);
    }

    /**
     * The bonus the server is about to grant. Spawning the orbs locally would double them once the real
     * ones arrive, so this only plays the pickup chime - the visual and the actual experience stay
     * server authoritative, which is what keeps the level bar correct.
     */
    public static void playPickupSound(ClientPlayerEntity player) {
        if (!OptimizerConfig.isEnabled(OptimizerFeature.XP_BOTTLE) || player == null) {
            return;
        }
        ClientWorld world = player.clientWorld;
        if (world == null) {
            return;
        }
        world.playSound(player, player.getX(), player.getY(), player.getZ(),
                SoundEvents.ENTITY_EXPERIENCE_ORB_PICKUP, SoundCategory.PLAYERS, 0.1F,
                (world.random.nextFloat() - world.random.nextFloat()) * 0.35F + 0.9F);
    }
}
