package walksy.optimizer.mixin;

import net.minecraft.entity.Entity;
import net.minecraft.item.EndCrystalItem;
import net.minecraft.item.ItemUsageContext;
import net.minecraft.util.ActionResult;
import net.minecraft.util.math.Box;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.List;

import static walksy.optimizer.WalksyCrystalOptimizer.getOptimizer;

@Mixin(EndCrystalItem.class)
abstract class EndCrystalItemMixin {
    // Ignore only locally broken crystals in this one placement check, never on the integrated server.
    @Redirect(method = "useOnBlock", at = @At(value = "INVOKE", target =
            "Lnet/minecraft/world/World;getOtherEntities(Lnet/minecraft/entity/Entity;Lnet/minecraft/util/math/Box;)Ljava/util/List;"))
    private List<Entity> placementBlockers(World world, Entity except, Box box) {
        if (!world.isClient) return world.getOtherEntities(except, box);
        return world.getOtherEntities(except, box, entity -> !getOptimizer().hidden(entity));
    }

    @Inject(method = "useOnBlock", at = @At("RETURN"))
    private void afterPlacement(ItemUsageContext context, CallbackInfoReturnable<ActionResult> cir) {
        if (context.getWorld().isClient && cir.getReturnValue().isAccepted()) {
            getOptimizer().placed(context.getBlockPos());
        }
    }
}
