package walksy.optimizer.mixin;

import net.minecraft.client.render.chunk.ChunkBuilder;
import net.minecraft.client.render.chunk.ChunkRendererRegionBuilder;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import static walksy.optimizer.WalksyCrystalOptimizer.getOptimizer;

@Mixin(ChunkBuilder.class)
abstract class ExplosionRebuildMixin {
    // Nearby chunk-builder modes normally compile important sections on the render thread.
    // Resubmit affected sections to Minecraft's existing worker queue during a blast instead.
    @Inject(method = "rebuild", at = @At("HEAD"), cancellable = true)
    private void deferBlastMesh(ChunkBuilder.BuiltChunk section, ChunkRendererRegionBuilder regions, CallbackInfo ci) {
        var optimizer = getOptimizer();
        if (!optimizer.config.deferExplosionMeshes()) return;
        var origin = section.getOrigin();
        if (optimizer.rebuilds.deferSection(origin.getX(), origin.getY(), origin.getZ())) {
            ((BuiltChunkInvoker) section).turtle$scheduleRebuild((ChunkBuilder) (Object) this, regions);
            ci.cancel();
        }
    }
}
