package endiq.turtleoptimizer.hit;

import endiq.turtleoptimizer.OptimizerConfig;
import endiq.turtleoptimizer.OptimizerFeature;

/**
 * PvP optimizer: never let the client throw a swing away.
 *
 * <p>{@code MinecraftClient#doAttack} refuses to attack while {@code attackCooldown > 0}, and on a miss
 * or a block click vanilla sets that cooldown to 10 ticks. That guard exists only to stop the client
 * spamming the server with packets while a button is held; it is not the server's attack cooldown, which
 * is enforced independently through the attack strength and the packet handler. Cancelling the local
 * guard therefore cannot create extra hits, it only stops the client from silently dropping a click the
 * player really made.</p>
 *
 * <p>The server's own limits are untouched: the reach is not changed, the attack strength bar is still
 * respected by the server, and anti-cheat still sees one attack packet per real click.</p>
 */
public final class PvpOptimizer {

    private PvpOptimizer() {
    }

    /**
     * Called before {@code doAttack} reads {@code attackCooldown}. Returns true when the cooldown should
     * be cleared for this click.
     *
     * <p>Only cleared when the cooldown is the short local anti-spam wait (10 ticks); the long 10000
     * tick value vanilla uses while the window is unfocused or a screen is open is left alone, because
     * swallowing that would turn clicks on the pause menu into attacks.</p>
     */
    public static boolean shouldClearCooldown(int cooldown) {
        if (!OptimizerConfig.isEnabled(OptimizerFeature.PVP)) {
            return false;
        }
        return cooldown > 0 && cooldown <= 10;
    }

    /**
     * Called when the attack is about to be issued. Vanilla resets the cooldown to 10 on a miss so the
     * next 10 ticks are ignored; with the optimizer on, the next click is allowed straight away.
     */
    public static int adjustCooldownAfterSwing(int cooldown) {
        if (!OptimizerConfig.isEnabled(OptimizerFeature.PVP)) {
            return cooldown;
        }
        return cooldown == 10 ? 0 : cooldown;
    }
}
