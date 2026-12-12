package walksy.optimizer.mixin;

import net.minecraft.client.network.ClientPlayNetworkHandler;
import net.minecraft.network.packet.s2c.play.ExplosionS2CPacket;
import net.minecraft.util.math.BlockPos;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import static walksy.optimizer.WalksyCrystalOptimizer.getOptimizer;

@Mixin(ClientPlayNetworkHandler.class)
abstract class AnchorNetworkMixin {
    // Mark before vanilla applies the explosion's block list, so important rebuilds can be deferred.
    @Inject(method = "onExplosion", at = @At(value = "INVOKE", target =
            "Lnet/minecraft/network/NetworkThreadUtils;forceMainThread(Lnet/minecraft/network/packet/Packet;Lnet/minecraft/network/listener/PacketListener;Lnet/minecraft/util/thread/ThreadExecutor;)V",
            shift = At.Shift.AFTER))
    private void markExplosion(ExplosionS2CPacket packet, CallbackInfo ci) {
        float radius = packet.getRadius();
        if (radius >= 4.5f && radius <= 6.5f) {
            var center = new BlockPos(packet.getX(), packet.getY(), packet.getZ());
            getOptimizer().rebuilds.mark(center.getX(), center.getY(), center.getZ());
        }
    }

    // RETURN runs on the client thread after vanilla applies the real affected-block list.
    @Inject(method = "onExplosion", at = @At("RETURN"))
    private void reconcile(ExplosionS2CPacket packet, CallbackInfo ci) {
        var center = new BlockPos(packet.getX(), packet.getY(), packet.getZ());
        getOptimizer().anchors.exploded(center);
    }
}
