package walksy.optimizer.mixin;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayNetworkHandler;
import net.minecraft.entity.EntityStatuses;
import net.minecraft.network.packet.s2c.play.EntityStatusS2CPacket;
import net.minecraft.network.packet.s2c.play.EntityTrackerUpdateS2CPacket;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import static walksy.optimizer.WalksyCrystalOptimizer.getOptimizer;

@Mixin(ClientPlayNetworkHandler.class)
abstract class TotemNetworkMixin {
    // After forceMainThread, before vanilla's sound, particles and floating item. Do not cancel them.
    @Inject(method = "onEntityStatus", at = @At(value = "INVOKE", target =
            "Lnet/minecraft/network/packet/s2c/play/EntityStatusS2CPacket;getEntity(Lnet/minecraft/world/World;)Lnet/minecraft/entity/Entity;"))
    private void onPop(EntityStatusS2CPacket packet, CallbackInfo ci) {
        if (packet.getStatus() != EntityStatuses.USE_TOTEM_OF_UNDYING) return;
        MinecraftClient client = MinecraftClient.getInstance();
        if (client.player != null && client.world != null && packet.getEntity(client.world) == client.player) {
            getOptimizer().totems.activate(client.player);
        }
    }

    @Inject(method = {"onInventory", "onScreenHandlerSlotUpdate"}, at = @At("RETURN"))
    private void afterInventoryUpdate(CallbackInfo ci) {
        getOptimizer().totems.inventoryChanged(MinecraftClient.getInstance().player);
    }

    @Inject(method = "onHealthUpdate", at = @At("RETURN"))
    private void afterHealthUpdate(CallbackInfo ci) {
        getOptimizer().totems.healthConfirmed();
        getOptimizer().consumables.healthConfirmed();
    }

    @Inject(method = "onEntityTrackerUpdate", at = @At("RETURN"))
    private void afterTrackedUpdate(EntityTrackerUpdateS2CPacket packet, CallbackInfo ci) {
        var player = MinecraftClient.getInstance().player;
        if (player == null || packet.id() != player.getId() || packet.getTrackedValues() == null) return;
        for (var entry : packet.getTrackedValues()) {
            if (entry.getData().equals(PlayerAbsorptionAccessor.turtle$absorption())) {
                getOptimizer().totems.absorptionConfirmed();
                break;
            }
        }
    }
}
