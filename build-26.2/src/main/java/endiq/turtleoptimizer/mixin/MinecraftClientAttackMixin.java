package endiq.turtleoptimizer.mixin;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import org.spongepowered.asm.mixin.Mixin;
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
 * <p>{@code Minecraft#startAttack} refuses to do anything while the player's attack strength ticker is
 * still counting, and the ticker is reset to 10 ticks after a miss or a block hit. It then acts on
 * {@code hitResult}, which was picked by the last rendered frame. Both are client side pacing decisions
 * with no effect on server authority, and both are the reason a click sometimes does nothing.</p>
 *
 * <p>This mixin clears the short ticker (never the long one used while the window is unfocused) and
 * re-runs vanilla's own pick immediately before the attack, so a target that moved into your crosshair
 * since the last frame is hit. Reach, the attack strength bar and the packet contents are all
 * untouched.</p>
 *
 * <p>The ticker is <b>not</b> a field on {@code Minecraft}, and it is {@code protected} on the entity,
 * so it is read and written through {@link LivingEntityAccessor}. Shadowing a field that does not exist
 * on the target class is a load-time crash, not a compile error - which is exactly what this file used
 * to do.</p>
 */
@Mixin(Minecraft.class)
public abstract class MinecraftClientAttackMixin {

    /**
     * Runs at the head of {@code startAttack}. When the local anti-spam ticker is what is blocking the
     * click, it is cleared here so the attack goes through on this tick.
     */
    @Inject(method = "startAttack", at = @At("HEAD"))
    private void turtle$beforeAttack(CallbackInfoReturnable<Boolean> cir) {
        Minecraft client = (Minecraft) (Object) this;
        LocalPlayer player = client.player;
        if (player == null || client.level == null) {
            return;
        }
        // Re-pick what the player is looking at right now, before vanilla reads hitResult.
        if (OptimizerConfig.isEnabled(OptimizerFeature.HIT)) {
            HitOptimizer.retarget(player, 1.0F);
        }
        // 100 is vanilla's "window unfocused / pause menu" value and must never be cleared.
        LivingEntityAccessor accessor = (LivingEntityAccessor) player;
        if (PvpOptimizer.shouldClearCooldown(accessor.turtle$getAttackStrengthTicker())) {
            accessor.turtle$setAttackStrengthTicker(0);
        }
    }
}
