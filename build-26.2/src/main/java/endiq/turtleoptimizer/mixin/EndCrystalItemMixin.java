package endiq.turtleoptimizer.mixin;

import net.minecraft.world.item.EndCrystalItem;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.InteractionResult;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import endiq.turtleoptimizer.Optimizer;

/**
 * The client branch of {@code EndCrystalItem#useOnBlock} only consumes the item; the crystal entity
 * itself is server only, so the client sees nothing until the spawn packet arrives a ping later. This
 * hook runs as soon as vanilla accepted the placement (right after {@code ItemStack#decrement}) and
 * spawns the predicted crystal.
 */
@Mixin(EndCrystalItem.class)
public class EndCrystalItemMixin {

    @Inject(method = "useOnBlock", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/item/ItemStack;decrement(I)V", shift = At.Shift.AFTER))
    private void turtle$onCrystalPlaced(UseOnContext context, CallbackInfoReturnable<InteractionResult> cir) {
        Optimizer.onCrystalItemUsed(context);
    }
}
