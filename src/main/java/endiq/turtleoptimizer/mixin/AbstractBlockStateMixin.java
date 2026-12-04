package endiq.turtleoptimizer.mixin;

import net.minecraft.block.AbstractBlock;
import net.minecraft.block.BlockState;
import net.minecraft.block.EntityShapeContext;
import net.minecraft.block.ShapeContext;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.shape.VoxelShape;
import net.minecraft.util.shape.Shapes;
import net.minecraft.world.BlockView;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import endiq.turtleoptimizer.Optimizer;
import endiq.turtleoptimizer.anchor.BlockClips;

/**
 * Reports an empty collision shape for blocks this client has clipped.
 *
 * <p>Adopted from the HCsCR mod. A clipped block stays visible and still renders normally, but the
 * local player walks straight through it, which is what makes "click the anchor and step off it" work
 * before the server has even acknowledged the click.</p>
 *
 * <p>The spoof is scoped as tightly as it can be: only when the shape is being asked for on behalf of an
 * entity ({@link EntityShapeContext}), only when that entity is the local player, and only for positions
 * this mod deliberately clipped. Every other entity, every other player and any server side code still
 * gets the real shape, so nothing can be walked through that was not clicked.</p>
 */
@Mixin(AbstractBlock.AbstractBlockState.class)
public abstract class AbstractBlockStateMixin {

    @Inject(method = "getCollisionShape(Lnet/minecraft/world/BlockView;Lnet/minecraft/util/math/BlockPos;"
            + "Lnet/minecraft/block/ShapeContext;)Lnet/minecraft/util/shape/VoxelShape;",
            at = @At("HEAD"), cancellable = true)
    private void turtle$getCollisionShape(BlockView world, BlockPos pos, ShapeContext context,
                                          CallbackInfoReturnable<VoxelShape> cir) {
        if (!(context instanceof EntityShapeContext entityContext)) {
            return;
        }
        if (!Optimizer.isLocalPlayer(entityContext.getEntity())) {
            return;
        }
        if (!BlockClips.shouldClip(pos)) {
            return;
        }
        cir.setReturnValue(Shapes.empty());
    }

    /**
     * The outline (the black wireframe box) uses a separate call. Clipping only the collision leaves a
     * box you can walk through but that still highlights, which looks like a bug rather than a feature,
     * so the outline is emptied for the same positions.
     */
    @Inject(method = "getOutlineShape(Lnet/minecraft/world/BlockView;Lnet/minecraft/util/math/BlockPos;"
            + "Lnet/minecraft/block/ShapeContext;)Lnet/minecraft/util/shape/VoxelShape;",
            at = @At("HEAD"), cancellable = true)
    private void turtle$getOutlineShape(BlockView world, BlockPos pos, ShapeContext context,
                                        CallbackInfoReturnable<VoxelShape> cir) {
        if (!BlockClips.shouldClip(pos)) {
            return;
        }
        cir.setReturnValue(Shapes.empty());
    }
}
