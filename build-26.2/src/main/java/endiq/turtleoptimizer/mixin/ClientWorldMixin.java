package endiq.turtleoptimizer.mixin;

import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import endiq.turtleoptimizer.Optimizer;

/**
 * Every block change that reaches the client goes through {@code handleBlockUpdate}, whether it is a
 * single block update or a delta chunk packet. This is where predictions are confirmed and where
 * leaving the world cleans up.
 */
@Mixin(ClientLevel.class)
public class ClientWorldMixin {

    @Inject(method = "handleBlockUpdate", at = @At("HEAD"))
    private void turtle$beforeBlockUpdate(BlockPos pos, BlockState state, int flags, CallbackInfo ci) {
        Optimizer.beforeBlockUpdate(pos);
    }

    @Inject(method = "handleBlockUpdate", at = @At("RETURN"))
    private void turtle$handleBlockUpdate(BlockPos pos, BlockState state, int flags, CallbackInfo ci) {
        if (pos != null) {
            Optimizer.onBlockUpdate(pos);
        }
    }

    @Inject(method = "processPendingUpdate", at = @At("RETURN"))
    private void turtle$processPendingUpdate(BlockPos pos, BlockState state, Vec3 playerPos, CallbackInfo ci) {
        if (pos != null) {
            Optimizer.onBlockUpdate(pos);
        }
    }

    @Inject(method = "disconnect", at = @At("HEAD"))
    private void turtle$disconnect(CallbackInfo ci) {
        Optimizer.onDisconnect();
    }
}
