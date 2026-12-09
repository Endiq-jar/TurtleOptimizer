package endiq.turtleoptimizer.hit;

import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.player.Player;

import endiq.turtleoptimizer.OptimizerConfig;
import endiq.turtleoptimizer.OptimizerFeature;

/**
 * Mace optimizer.
 *
 * <p><b>Important:</b> Minecraft 1.19.2 has no mace. The item was added in 1.21 with the trial chambers,
 * and it does not exist in this version's item registry at all, so there is nothing for a 1.19.2 mod to
 * speed up. This class therefore implements the part of a mace that 1.19.2 <em>does</em> have: a smash
 * attack, i.e. a critical hit landed while falling.</p>
 *
 * <p>A critical hit is decided on the server from your fall distance and your on-ground state at the
 * moment the attack packet is processed. If the server still believes you are on the ground, the crit is
 * lost and your hit does 50% less damage, which on a 100 ms connection is a real and frequent
 * occurrence: you jump, you click as you come down, and the server thinks you were still standing.
 * Sending a movement packet that states your falling state immediately before the attack packet is what
 * makes the crit land reliably and instantly, and it is genuinely the "zero ping smash" of this version.</p>
 */
public final class MaceOptimizer {

    private MaceOptimizer() {
    }

    /**
     * Whether this attack should be preceded by a movement update that reports the falling state.
     *
     * <p>Only when the player is actually falling and not on the ground - this never invents a crit,
     * it only makes sure the server hears about the fall the player is already in.</p>
     */
    public static boolean shouldSyncFallState(Player player) {
        if (!OptimizerConfig.isEnabled(OptimizerFeature.MACE) || !(player instanceof LocalPlayer)) {
            return false;
        }
        return !player.onGround() && player.fallDistance > 0.0F && !player.isInWater();
    }

    /**
     * True when the attack the player is about to land will be a critical hit, computed the same way
     * {@code Player#attack} checks it on the server.
     */
    public static boolean willCrit(Player player, LivingEntity target) {
        if (player == null || target == null) {
            return false;
        }
        // Exactly the predicate Player#attack uses, including the sprint rule: a sprinting
        // player cannot crit, and pretending otherwise would show a crit that never lands.
        return player.fallDistance > 0.0F
                && !player.onGround()
                && !player.onClimbable()
                && !player.isInWater()
                && !player.hasStatusEffect(net.minecraft.world.effect.MobEffects.BLINDNESS)
                && !player.hasVehicle()
                && !player.isSprinting();
    }
}
