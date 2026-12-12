package walksy.optimizer.mixin;

import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.WorldRenderer;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.Entity;
import net.minecraft.entity.decoration.EndCrystalEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import static walksy.optimizer.WalksyCrystalOptimizer.getOptimizer;

@Mixin(WorldRenderer.class)
abstract class WorldRendererMixin {
    @Inject(method = "scheduleChunkRender(IIIZ)V", at = @At("HEAD"), cancellable = true)
    private void deferExplosionMeshes(int x, int y, int z, boolean important, CallbackInfo ci) {
        var optimizer = getOptimizer();
        if (important && optimizer.config.deferExplosionMeshes() && optimizer.rebuilds.defer(x, y, z)) {
            // Recursion is intentional: false selects Minecraft's regular background rebuild queue.
            ((WorldRendererInvoker) (Object) this).turtle$schedule(x, y, z, false);
            ci.cancel();
        }
    }

    @Inject(method = "renderEntity", at = @At("HEAD"), cancellable = true)
    private void hideBroken(Entity entity, double x, double y, double z, float delta, MatrixStack matrices,
                            VertexConsumerProvider consumers, CallbackInfo ci) {
        if (entity instanceof EndCrystalEntity && getOptimizer().hidden(entity)) ci.cancel();
    }
}
