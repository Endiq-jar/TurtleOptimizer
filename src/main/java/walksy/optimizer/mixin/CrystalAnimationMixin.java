package walksy.optimizer.mixin;

import net.minecraft.client.render.entity.EndCrystalEntityRenderer;
import net.minecraft.entity.decoration.EndCrystalEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

import static walksy.optimizer.WalksyCrystalOptimizer.getOptimizer;

@Mixin(EndCrystalEntityRenderer.class)
abstract class CrystalAnimationMixin {
    @Redirect(method = "render(Lnet/minecraft/entity/decoration/EndCrystalEntity;FFLnet/minecraft/client/util/math/MatrixStack;Lnet/minecraft/client/render/VertexConsumerProvider;I)V",
            at = @At(value = "FIELD", target = "Lnet/minecraft/entity/decoration/EndCrystalEntity;endCrystalAge:I"))
    private int rotationAge(EndCrystalEntity crystal) {
        return getOptimizer().renderAge(crystal);
    }

    @Redirect(method = "getYOffset", at = @At(value = "FIELD",
            target = "Lnet/minecraft/entity/decoration/EndCrystalEntity;endCrystalAge:I"))
    private static int bobAge(EndCrystalEntity crystal) {
        return getOptimizer().renderAge(crystal);
    }
}
