package endiq.turtleoptimizer.mixin;

import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import endiq.turtleoptimizer.Optimizer;
import endiq.turtleoptimizer.consumable.ConsumableOptimizer;

/**
 * Hooks the vanilla consume path so food finishes on the client tick it runs out.
 *
 * <p>{@code LivingEntity#tickItemStackUsage} decrements the use counter and then, on the tick it hits
 * zero, calls {@code consumeItem()} - but only {@code if (!world.isClientSide)}. That single guard is the
 * whole reason eating feels a ping late. This mixin calls the same finish for the local player when the
 * guard is about to reject it, using {@link ConsumableOptimizer} so the stack, the hunger bar and the
 * sound all move together.</p>
 */
@Mixin(LivingEntity.class)
public abstract class LivingEntityMixin {

    @Inject(method = "tickItemStackUsage", at = @At("TAIL"))
    private void turtle$tickItemStackUsage(ItemStack stack, CallbackInfo ci) {
        LivingEntity self = (LivingEntity) (Object) this;
        if (!(self instanceof LocalPlayer player) || !Optimizer.isLocalPlayer(player)) {
            return;
        }
        // Vanilla already consumed it server side; on the client the counter reaching zero is the last
        // chance to finish the meal locally in the same tick.
        if (player.getUseItemRemainingTicks() != 0 || !player.isUsingItem()) {
            return;
        }
        ConsumableOptimizer.onUseFinished(player, stack);
    }
}
