package walksy.optimizer.mixin;

import net.minecraft.block.BlockState;
import net.minecraft.block.RespawnAnchorBlock;
import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Items;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Hand;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import static walksy.optimizer.WalksyCrystalOptimizer.getOptimizer;

@Mixin(RespawnAnchorBlock.class)
abstract class AnchorMixin {
    @Inject(method = "onUse", at = @At("RETURN"))
    private void afterUse(BlockState state, World world, BlockPos pos, PlayerEntity player, Hand hand,
                          BlockHitResult hit, CallbackInfoReturnable<ActionResult> cir) {
        if (!world.isClient || player != MinecraftClient.getInstance().player || player.isSpectator()
                || !cir.getReturnValue().isAccepted() || RespawnAnchorBlock.isNether(world)) return;
        int charges = state.get(RespawnAnchorBlock.CHARGES);
        // The last glowstone may have been consumed by onUse; compare the resulting state too.
        if (charges > 0 && world.getBlockState(pos).equals(state)
                && (charges == 4 || !player.getStackInHand(hand).isOf(Items.GLOWSTONE))) {
            getOptimizer().ignite(pos);
        }
    }
}
