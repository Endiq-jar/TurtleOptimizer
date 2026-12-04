package endiq.turtleoptimizer.mixin;

import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.util.math.MathHelper;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

import endiq.turtleoptimizer.input.InputOptimizer;
import endiq.turtleoptimizer.totem.TotemOptimizer;

/**
 * Input optimizer: send movement sooner.
 *
 * <p>Vanilla decides whether a position packet is worth sending by comparing the squared movement
 * against {@code square(2.0E-4)}. That is the only thing redirected here: the packets themselves, their
 * order, and vanilla's twenty tick keepalive are untouched, so the server sees a perfectly ordinary
 * client that simply reports small movements a little sooner.</p>
 *
 * <p>After a totem pop the same redirect is used to force one update through. The server's inventory
 * sync can arrive before it has a fresh position for us, which is what briefly re-shows a totem that was
 * already consumed.</p>
 */
@Mixin(ClientPlayerEntity.class)
public abstract class ClientPlayerEntityMixin {

    @Redirect(method = "sendMovementPackets",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/util/math/MathHelper;square(D)D"))
    private double turtle$threshold(double value) {
        // Only vanilla's 2.0E-4 threshold is affected; any other caller keeps the original value.
        if (Math.abs(value - 2.0E-4) > 1.0E-12) {
            return MathHelper.square(value);
        }
        if (TotemOptimizer.wantsExtraUpdate()) {
            // Report a threshold of zero for one tick, which makes any movement at all send a packet.
            return 0.0D;
        }
        // Return the squared threshold directly: vanilla's square(2.0E-4) result is what this
        // redirect replaces, and the delta it is compared against is already squared.
        return InputOptimizer.squaredThreshold();
    }
}
