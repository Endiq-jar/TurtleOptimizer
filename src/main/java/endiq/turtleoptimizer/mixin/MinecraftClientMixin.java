package endiq.turtleoptimizer.mixin;

import net.minecraft.client.MinecraftClient;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import endiq.turtleoptimizer.Optimizer;

/**
 * One tick hook is enough to expire stale predictions and drop crystals whose base disappeared.
 */
@Mixin(MinecraftClient.class)
public class MinecraftClientMixin {

    @Inject(method = "tick", at = @At("HEAD"))
    private void turtle$tick(CallbackInfo ci) {
        Optimizer.tick();
    }
}
