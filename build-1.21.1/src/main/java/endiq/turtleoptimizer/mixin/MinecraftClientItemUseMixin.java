package endiq.turtleoptimizer.mixin;

import net.minecraft.client.MinecraftClient;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import endiq.turtleoptimizer.OptimizerConfig;
import endiq.turtleoptimizer.OptimizerFeature;

/**
 * Item use optimizer: stop the client's four tick repeat from swallowing a right click.
 *
 * <p>When the use button is held, vanilla runs {@code doItemUse} at most once every four ticks
 * ({@code itemUseCooldown}), and {@code doItemUse} itself sets the counter. That pacing exists purely to
 * stop a held button from spamming interactions; the server validates every interaction independently
 * and simply ignores the ones it does not like. Dropping the client counter therefore cannot create a
 * duplicated action, it only means a click you really made is not silently discarded.</p>
 *
 * <p>This is the one optimization that also speeds up things the mod does not predict (opening a chest,
 * flipping a lever, placing a block), which is why it is gated behind the extreme level rather than
 * being on at every level.</p>
 */
@Mixin(MinecraftClient.class)
public abstract class MinecraftClientItemUseMixin {

    /** Vanilla's local item use repeat counter. Private, so it has to be shadowed. */
    @Shadow
    private int itemUseCooldown;

    @Inject(method = "tick", at = @At("HEAD"))
    private void turtle$tickItemUse(CallbackInfo ci) {
        if (!OptimizerConfig.isEnabled(OptimizerFeature.ITEM_USE)) {
            return;
        }
        if (this.itemUseCooldown > 0) {
            this.itemUseCooldown = 0;
        }
    }
}
