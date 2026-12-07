package endiq.turtleoptimizer.projectile;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.level.block.LevelEvent;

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
    public static void playLanding(ClientLevel world, Vec3 pos) {
        if (!OptimizerConfig.isEnabled(OptimizerFeature.XP_BOTTLE) || world == null || pos == null) {
            return;
        }
        BlockPos blockPos = new BlockPos(net.minecraft.world.phys.Mth.floor(pos.x), net.minecraft.world.phys.Mth.floor(pos.y), net.minecraft.world.phys.Mth.floor(pos.z));
        world.levelEvent(WorldEvents.SPLASH_POTION_SPLASHED, blockPos, PotionContents.getColor(Potions.WATER));
        OptimizerConfig.debug("xp bottle splash at {}", blockPos);
    }
}
