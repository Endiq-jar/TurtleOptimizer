package endiq.turtleoptimizer.mixin;

import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import endiq.turtleoptimizer.Optimizer;

/**
 * One tick hook is enough to expire stale predictions and drop crystals whose base disappeared.
 */
@Mixin(Minecraft.class)
public class MinecraftClientMixin {

    @Inject(method = "tick", at = @At("HEAD"))
    private void turtle$tick(CallbackInfo ci) {
        Optimizer.tick();
    }
}
