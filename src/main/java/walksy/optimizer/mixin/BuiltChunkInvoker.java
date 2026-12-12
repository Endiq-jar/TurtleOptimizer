package walksy.optimizer.mixin;

import net.minecraft.client.render.chunk.ChunkBuilder;
import net.minecraft.client.render.chunk.ChunkRendererRegionBuilder;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(ChunkBuilder.BuiltChunk.class)
public interface BuiltChunkInvoker {
    @Invoker("scheduleRebuild")
    void turtle$scheduleRebuild(ChunkBuilder builder, ChunkRendererRegionBuilder regions);
}
