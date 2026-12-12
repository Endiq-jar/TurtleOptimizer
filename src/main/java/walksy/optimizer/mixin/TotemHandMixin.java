package walksy.optimizer.mixin;

import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.item.HeldItemRenderer;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import static walksy.optimizer.WalksyCrystalOptimizer.getOptimizer;

@Mixin(HeldItemRenderer.class)
abstract class TotemHandMixin {
    @Shadow private ItemStack mainHand;
    @Shadow private ItemStack offHand;
    @Shadow private float equipProgressMainHand;
    @Shadow private float prevEquipProgressMainHand;
    @Shadow private float equipProgressOffHand;
    @Shadow private float prevEquipProgressOffHand;

    // The model cache can trail the actual inventory by several frames during re-equipping.
    @Inject(method = "renderItem(FLnet/minecraft/client/util/math/MatrixStack;Lnet/minecraft/client/render/VertexConsumerProvider$Immediate;Lnet/minecraft/client/network/ClientPlayerEntity;I)V",
            at = @At("HEAD"))
    private void syncTotemModels(float delta, MatrixStack matrices, VertexConsumerProvider.Immediate consumers,
                                 ClientPlayerEntity player, int light, CallbackInfo ci) {
        if (!getOptimizer().config.totemAntiGhost()) return;
        ItemStack main = player.getMainHandStack();
        ItemStack off = player.getOffHandStack();
        if (main != mainHand && (main.isOf(Items.TOTEM_OF_UNDYING) || mainHand.isOf(Items.TOTEM_OF_UNDYING))) {
            mainHand = main;
            prevEquipProgressMainHand = equipProgressMainHand = 1;
        }
        if (off != offHand && (off.isOf(Items.TOTEM_OF_UNDYING) || offHand.isOf(Items.TOTEM_OF_UNDYING))) {
            offHand = off;
            prevEquipProgressOffHand = equipProgressOffHand = 1;
        }
    }
}
