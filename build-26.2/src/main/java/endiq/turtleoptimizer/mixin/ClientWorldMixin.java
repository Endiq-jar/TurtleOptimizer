package endiq.turtleoptimizer.mixin;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import endiq.turtleoptimizer.Optimizer;

/**
 * Every block change that reaches the client is reconciled here, whether it arrived as a single block
 * update or came out of a delta chunk packet.
 *
 * <p>The Yarn names this mod was written against had {@code handleBlockUpdate} and
 * {@code processPendingUpdate} on the world. In 26.2 both packet handlers moved to
 * {@code ClientPacketListener} and the world only got {@code setServerVerifiedBlockState}, so the hook
 * lives at the one place every path funnels through. {@code setBlock} is covered as well: it is what the
 * pending-update path calls when it finally applies a queued change, and it is not private.</p>
 */
@Mixin(ClientLevel.class)
public class ClientWorldMixin {

    /** The server's authoritative state is about to overwrite this position: confirm what we predicted. */
    @Inject(method = "setServerVerifiedBlockState", at = @At("HEAD"))
    private void turtle$beforeServerBlockState(BlockPos pos, BlockState state, int flags, CallbackInfo ci) {
        if (pos != null) {
            Optimizer.beforeBlockUpdate(pos);
            Optimizer.onBlockUpdate(pos);
        }
    }

    /**
     * The pending-update path applies its queued change through {@code setBlock}; same confirmation.
     *
     * <p>{@code setBlock} returns {@code boolean}, so this has to take a
     * {@code CallbackInfoReturnable}. A plain {@code CallbackInfo} compiles but is rejected when the
     * mixin is applied, which takes the client down during bootstrap - the return value is part of the
     * handler's signature, not a detail you can leave out.</p>
     */
    @Inject(method = "setBlock", at = @At("RETURN"))
    private void turtle$afterSetBlock(BlockPos pos, BlockState state, int flags, int recursionLeft,
                                      CallbackInfoReturnable<Boolean> cir) {
        if (pos != null) {
            Optimizer.onBlockUpdate(pos);
        }
    }
}
