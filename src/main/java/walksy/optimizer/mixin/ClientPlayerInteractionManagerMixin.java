package walksy.optimizer.mixin;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.network.ClientPlayerInteractionManager;
import net.minecraft.entity.Entity;
import net.minecraft.entity.decoration.EndCrystalEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Hand;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.math.BlockPos;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import walksy.optimizer.Optimizer;

/**
 * Hooks the two client side interactions this mod speeds up: right clicking a block (anchor, crystal
 * placement) and left clicking an entity (crystal breaking).
 */
@Mixin(ClientPlayerInteractionManager.class)
public abstract class ClientPlayerInteractionManagerMixin {

    /** Set while our own prediction triggered another {@code interactBlock}, to stop the recursion. */
    @Unique
    private static boolean turtle$predicting;

    /**
     * When vanilla clicks a block this mod faked locally (an anchor that already exploded), report the
     * position the server knows about instead, otherwise the server would see a click on empty air.
     */
    @ModifyVariable(method = "interactBlock", at = @At("HEAD"), argsOnly = true)
    private BlockHitResult turtle$remapHitResult(BlockHitResult hitResult) {
        if (turtle$predicting) {
            return hitResult;
        }
        ClientPlayerEntity player = MinecraftClient.getInstance().player;
        if (player == null) {
            return hitResult;
        }
        BlockPos origin = hitResult.getBlockPos();
        BlockPos logical = walksy.optimizer.world.GhostWorld.logicalPos(player.clientWorld, origin);
        if (logical.equals(origin)) {
            return hitResult;
        }
        return new BlockHitResult(hitResult.getPos(), hitResult.getSide(), logical, hitResult.isInsideBlock());
    }

    /**
     * Run the prediction right after vanilla answered a right click: the block itself was already
     * handled and the packet already sent.
     */
    @Inject(method = "interactBlock", at = @At("RETURN"))
    private void turtle$afterInteractBlock(ClientPlayerEntity player, Hand hand, BlockHitResult hitResult,
                                           CallbackInfoReturnable<ActionResult> cir) {
        if (turtle$predicting || !Optimizer.isLocalPlayer(player)) {
            return;
        }
        turtle$predicting = true;
        try {
            Optimizer.onUseBlock(player, hand, hitResult);
        } finally {
            turtle$predicting = false;
        }
    }

    /**
     * Crystal breaking: the explosion is played and the crystal vanishes before the server answered.
     * Vanilla's own handling is skipped so it cannot damage a crystal that is already gone.
     */
    @Inject(method = "attackEntity", at = @At("HEAD"))
    private void turtle$attackEntity(PlayerEntity player, Entity target, CallbackInfo ci) {
        if (!(target instanceof EndCrystalEntity)) {
            return;
        }
        if (player instanceof ClientPlayerEntity clientPlayer) {
            Optimizer.onAttackEntity(clientPlayer, target);
        }
    }
}
