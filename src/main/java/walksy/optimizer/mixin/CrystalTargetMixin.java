package walksy.optimizer.mixin;

import net.minecraft.entity.decoration.EndCrystalEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import static walksy.optimizer.WalksyCrystalOptimizer.getOptimizer;

@Mixin(EndCrystalEntity.class)
abstract class CrystalTargetMixin {
    @Inject(method = "canHit", at = @At("HEAD"), cancellable = true)
    private void skipHidden(CallbackInfoReturnable<Boolean> cir) {
        EndCrystalEntity crystal = (EndCrystalEntity) (Object) this;
        if (crystal.world.isClient && getOptimizer().hidden(crystal)) cir.setReturnValue(false);
    }
}
