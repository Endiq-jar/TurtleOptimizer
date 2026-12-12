package walksy.optimizer.mixin;

import net.minecraft.client.gui.hud.InGameHud;
import net.minecraft.client.network.ClientPlayerEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArgs;
import org.spongepowered.asm.mixin.injection.invoke.arg.Args;

import static walksy.optimizer.WalksyCrystalOptimizer.getOptimizer;

@Mixin(InGameHud.class)
abstract class TotemHudMixin {
    // Predict only the rendered hearts. Never change actual player health or the death check.
    @ModifyArgs(method = "renderStatusBars", at = @At(value = "INVOKE", target =
            "Lnet/minecraft/client/gui/hud/InGameHud;renderHealthBar(Lnet/minecraft/client/util/math/MatrixStack;Lnet/minecraft/entity/player/PlayerEntity;IIIIFIIIZ)V"))
    private void previewHearts(Args args) {
        if (!(args.get(1) instanceof ClientPlayerEntity player)) return;
        var totems = getOptimizer().totems;
        if (totems.previewHealth(player)) {
            args.set(7, 1); // previous health, to prevent stale damage flashes
            args.set(8, 1);
        }
        if (totems.previewAbsorption(player)) args.set(9, 8);
    }
}
