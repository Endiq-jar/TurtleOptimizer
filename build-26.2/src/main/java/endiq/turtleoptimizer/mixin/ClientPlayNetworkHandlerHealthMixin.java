package endiq.turtleoptimizer.mixin;

import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.network.protocol.game.ClientboundSetHealthPacket;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import endiq.turtleoptimizer.totem.TotemOptimizer;

/**
 * Watches the server's health update so a totem pop can be mirrored the instant it is confirmed.
 *
 * <p>This is deliberately driven by the server's health packet rather than predicted ahead of it. The
 * pop is real - the server has already consumed the totem - so mirroring it here cannot invent a totem
 * use that never happened. What it buys is that the item leaves your hand, the particles play and the
 * floating totem appears on the same frame the health bar moves, instead of waiting for the separate
 * inventory sync that vanilla relies on.</p>
 */
@Mixin(ClientPacketListener.class)
public abstract class ClientPlayNetworkHandlerHealthMixin {

    @Inject(method = "handleSetHealth", at = @At("HEAD"))
    private void turtle$handleSetHealth(ClientboundSetHealthPacket packet, CallbackInfo ci) {
        if (packet == null) {
            return;
        }
        TotemOptimizer.onHealthUpdate(packet.getHealth());
    }
}
