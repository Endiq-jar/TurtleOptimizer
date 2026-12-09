package endiq.turtleoptimizer.mixin;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import endiq.turtleoptimizer.OptimizerConfig;
import endiq.turtleoptimizer.OptimizerFeature;
import endiq.turtleoptimizer.hit.HitOptimizer;
import endiq.turtleoptimizer.hit.PvpOptimizer;

/**
 * Hit optimizer: re-decide the target on the click, and never let the local cooldown eat a swing.
 *
 * <p>{@code Minecraft#startAttack} refuses to do anything while {@code attackStrengthTicker > 0}, and
 * the ticker is set to 10 ticks after a miss or a block hit. It then acts on {@code hitResult}, which was
 * picked by the last rendered frame. Both are client side pacing decisions with no effect on server
 * authority, and both are the reason a click sometimes does nothing.</p>
 *
 * <p>This mixin clears the short ticker (never the 10000 tick one used while the window is unfocused)
 * and re-runs vanilla's own pick immediately before the attack, so a target that moved into your
 * crosshair since the last frame is hit. Reach, the attack strength bar and the packet contents are all
 * untouched.</p>
 */
@Mixin(Minecraft.class)
public abstract class MinecraftClientAttackMixin {

    /** Vanilla's local attack anti-spam counter. Protected, so it has to be shadowed. */
    @Shadow
    protected int attackStrengthTicker;

    /**
     * Runs at the head of {@code startAttack}. When the local anti-spam cooldown is what is blocking
     * the click, it is cleared here so the attack goes through on this tick.
     */
    @Inject(method = "startAttack", at = @At("HEAD"))
    private void turtle$beforeAttack(CallbackInfoReturnable<Boolean> cir) {
        Minecraft client = (Minecraft) (Object) this;
        LocalPlayer player = client.player;
        if (player == null || client.level == null) {
            return;
        }
        // Re-pick what the player is looking at right now, before vanilla reads crosshairTarget.
        if (OptimizerConfig.isEnabled(OptimizerFeature.HIT)) {
            HitOptimizer.retarget(player, 1.0F);
        }
        // 10000 is vanilla's "window unfocused / pause menu" value and must never be cleared.
        if (PvpOptimizer.shouldClearCooldown(this.attackStrengthTicker)) {
            this.attackStrengthTicker = 0;
        }
    }
}
