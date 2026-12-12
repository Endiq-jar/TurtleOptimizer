package walksy.optimizer.mixin;

import net.minecraft.block.BlockState;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvent;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.math.BlockPos;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import static walksy.optimizer.WalksyCrystalOptimizer.getOptimizer;

@Mixin(ClientWorld.class)
abstract class ClientWorldMixin {
    // Single updates and chunk deltas both pass here, including same-state corrections.
    @Inject(method = "handleBlockUpdate", at = @At("RETURN"))
    private void reconcile(BlockPos pos, BlockState state, int flags, CallbackInfo ci) {
        getOptimizer().anchors.updated((ClientWorld) (Object) this, pos, state);
    }

    @Inject(method = "playSound(DDDLnet/minecraft/sound/SoundEvent;Lnet/minecraft/sound/SoundCategory;FFZJ)V",
            at = @At("HEAD"), cancellable = true)
    private void suppressEcho(double x, double y, double z, SoundEvent sound, SoundCategory category,
                              float volume, float pitch, boolean distance, long seed, CallbackInfo ci) {
        if (sound == SoundEvents.ENTITY_GENERIC_EXPLODE && category == SoundCategory.BLOCKS
                && getOptimizer().consumeSound(new BlockPos(x, y, z))) ci.cancel();
    }
}
