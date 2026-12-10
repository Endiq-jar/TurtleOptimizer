package endiq.turtleoptimizer.projectile;

import net.minecraft.client.world.ClientWorld;
import net.minecraft.component.type.PotionContentsComponent;
import net.minecraft.potion.Potions;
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
    /**
     * The colour vanilla uses for a water splash, as the world-event payload.
     *
     * <p>This used to be {@code PotionContentsComponent.getColor(Potions.WATER)}. 1.21.4 made the
     * potion registry entry the thing you look up rather than the int the event wants, so the value
     * is stated directly. It is a constant of the game, not a tuning knob.</p>
     */
    private static final int WATER_SPLASH_COLOR = 0x385DC6;

    public static void playLanding(ClientWorld world, Vec3d pos) {
        if (!OptimizerConfig.isEnabled(OptimizerFeature.XP_BOTTLE) || world == null || pos == null) {
            return;
        }
        BlockPos blockPos = new BlockPos(net.minecraft.util.math.MathHelper.floor(pos.x), net.minecraft.util.math.MathHelper.floor(pos.y), net.minecraft.util.math.MathHelper.floor(pos.z));
        world.syncWorldEvent(WorldEvents.SPLASH_POTION_SPLASHED, blockPos, WATER_SPLASH_COLOR);
        OptimizerConfig.debug("xp bottle splash at {}", blockPos);
    }
}
