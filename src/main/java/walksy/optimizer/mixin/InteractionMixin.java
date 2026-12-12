package walksy.optimizer.mixin;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerInteractionManager;
import net.minecraft.entity.Entity;
import net.minecraft.entity.decoration.EndCrystalEntity;
import net.minecraft.entity.player.PlayerEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import static walksy.optimizer.WalksyCrystalOptimizer.getOptimizer;

@Mixin(ClientPlayerInteractionManager.class)
abstract class InteractionMixin {
    @Inject(method = "clickSlot", at = @At("RETURN"))
    private void afterSlotClick(CallbackInfo ci) {
        getOptimizer().totems.inventoryChanged(MinecraftClient.getInstance().player);
    }

    @Inject(method = "attackEntity", at = @At("RETURN"))
    private void afterAttack(PlayerEntity player, Entity target, CallbackInfo ci) {
        if (!player.isSpectator() && target instanceof EndCrystalEntity crystal) {
            getOptimizer().attacked(crystal);
        }
    }
}
