package walksy.optimizer.mixin;

import net.minecraft.client.network.ClientPlayNetworkHandler;
import net.minecraft.network.packet.s2c.play.EntitySpawnS2CPacket;
import net.minecraft.network.packet.s2c.play.ExplosionS2CPacket;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import walksy.optimizer.Optimizer;

/**
 * Watches the two packets that confirm (or contradict) a prediction: the spawn of a crystal this
 * client already drew, and the explosion of a crystal this client already blew up.
 */
@Mixin(ClientPlayNetworkHandler.class)
public abstract class ClientPlayNetworkHandlerMixin {

    /**
     * The server spawned a crystal. If it is the one we predicted, the stand-in is swapped for the
     * real entity without anything changing on screen.
     */
    @Inject(method = "onEntitySpawn", at = @At("RETURN"))
    private void turtle$onEntitySpawn(EntitySpawnS2CPacket packet, CallbackInfo ci) {
        Optimizer.onCrystalSpawnPacket(packet);
    }

    /**
     * The server is exploding something this client already exploded a ping ago, so the whole packet
     * is dropped: no second sound, no second particle burst, and no stale block states written over
     * the predictions (the affected blocks are applied directly in {@code handleServerExplosion}).
     */
    @Inject(method = "onExplosion", at = @At("HEAD"), cancellable = true)
    private void turtle$onExplosion(ExplosionS2CPacket packet, CallbackInfo ci) {
        if (Optimizer.handleServerExplosion(packet)) {
            ci.cancel();
        }
    }
}
