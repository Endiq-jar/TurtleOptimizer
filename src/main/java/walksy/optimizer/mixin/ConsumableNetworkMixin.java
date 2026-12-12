package walksy.optimizer.mixin;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayNetworkHandler;
import net.minecraft.entity.effect.StatusEffect;
import net.minecraft.network.packet.s2c.play.EntityStatusEffectS2CPacket;
import net.minecraft.network.packet.s2c.play.RemoveEntityStatusEffectS2CPacket;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import static walksy.optimizer.WalksyCrystalOptimizer.getOptimizer;

@Mixin(ClientPlayNetworkHandler.class)
abstract class ConsumableNetworkMixin {
    @Inject(method = "onEntityStatusEffect", at = @At("RETURN"))
    private void confirmEffect(EntityStatusEffectS2CPacket packet, CallbackInfo ci) {
        var player = MinecraftClient.getInstance().player;
        if (player != null && packet.getEntityId() == player.getId()) {
            getOptimizer().consumables.effectConfirmed(player, packet.getEffectId());
        }
    }

    @Inject(method = "onRemoveEntityStatusEffect", at = @At("RETURN"))
    private void confirmRemoval(RemoveEntityStatusEffectS2CPacket packet, CallbackInfo ci) {
        var client = MinecraftClient.getInstance();
        var player = client.player;
        if (player != null && client.world != null && packet.getEntity(client.world) == player) {
            StatusEffect type = packet.getEffectType();
            getOptimizer().consumables.effectConfirmed(player, type);
        }
    }
}
