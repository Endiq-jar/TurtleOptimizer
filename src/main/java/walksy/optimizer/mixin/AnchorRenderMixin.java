package walksy.optimizer.mixin;

import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.client.render.chunk.ChunkRendererRegion;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import static walksy.optimizer.WalksyCrystalOptimizer.getOptimizer;

@Mixin(ChunkRendererRegion.class)
abstract class AnchorRenderMixin {
    @Shadow @Final private World world;

    // Substitute air only in the mesh builder, including its neighboring-face queries.
    @Inject(method = "getBlockState", at = @At("RETURN"), cancellable = true)
    private void renderPlaceholder(BlockPos pos, CallbackInfoReturnable<BlockState> cir) {
        if (getOptimizer().anchors.hidden(world, pos, cir.getReturnValue())) {
            cir.setReturnValue(Blocks.AIR.getDefaultState());
        }
    }
}
