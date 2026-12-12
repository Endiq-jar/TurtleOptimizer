package walksy.optimizer.mixin;

import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import static walksy.optimizer.WalksyCrystalOptimizer.getOptimizer;

@Mixin(LivingEntity.class)
abstract class ConsumableUseMixin {
    @Shadow protected int itemUseTimeLeft;

    // Move only the local eat/drink action to its final tick; let vanilla finish it exactly once.
    @Inject(method = "tickActiveItemStack", at = @At("HEAD"))
    private void finishLocalConsumable(CallbackInfo ci) {
        Object self = this;
        if (self instanceof ClientPlayerEntity player && player.getWorld().isClient
                && getOptimizer().consumables.shouldCompleteNow(player)) {
            // Snapshot before vanilla can clear the active-hand reference on its finish path.
            getOptimizer().consumables.beforeFinish(player);
            itemUseTimeLeft = ConsumableWindow.fastForward(itemUseTimeLeft, true, true);
        }
    }

    @Inject(method = "consumeItem", at = @At("RETURN"))
    private void predictConsumableEffects(CallbackInfo ci) {
        Object self = this;
        if (self instanceof ClientPlayerEntity player && player.getWorld().isClient) {
            getOptimizer().consumables.afterFinish(player);
        }
    }
}
