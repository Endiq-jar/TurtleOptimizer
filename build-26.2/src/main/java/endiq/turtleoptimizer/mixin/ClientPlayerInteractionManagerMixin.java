package endiq.turtleoptimizer.mixin;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.multiplayer.MultiPlayerGameMode;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.boss.enderdragon.EndCrystal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.core.BlockPos;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import endiq.turtleoptimizer.Optimizer;
import endiq.turtleoptimizer.projectile.ProjectileOptimizer;

/**
 * Hooks the two client side interactions this mod speeds up: right clicking a block (anchor, crystal
 * placement) and left clicking an entity (crystal breaking).
 */
@Mixin(MultiPlayerGameMode.class)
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
        LocalPlayer player = Minecraft.getInstance().player;
        if (player == null) {
            return hitResult;
        }
        BlockPos origin = hitResult.getBlockPos();
        BlockPos logical = endiq.turtleoptimizer.world.GhostWorld.logicalPos((net.minecraft.client.multiplayer.ClientLevel) player.level(), origin);
        if (logical.equals(origin)) {
            return hitResult;
        }
        return new BlockHitResult(hitResult.getLocation(), hitResult.getDirection(), logical, hitResult.isInside());
    }

    /**
     * Run the prediction right after vanilla answered a right click: the block itself was already
     * handled and the packet already sent.
     */
    @Inject(method = "interactBlock", at = @At("RETURN"))
    private void turtle$afterInteractBlock(LocalPlayer player, InteractionHand hand, BlockHitResult hitResult,
                                           CallbackInfoReturnable<InteractionResult> cir) {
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
     * Right clicking with an item in hand. Vanilla already ran {@code Item#use} on the client (which
     * throws nothing, because the throw happens in the server branch), so this is where pearls,
     * snowballs, eggs, bottles and charged crossbows get predicted.
     */
    @Inject(method = "interactItem", at = @At("RETURN"))
    private void turtle$afterInteractItem(Player player, InteractionHand hand,
                                          CallbackInfoReturnable<InteractionResult> cir) {
        if (player instanceof LocalPlayer clientPlayer && Optimizer.isLocalPlayer(player)) {
            ProjectileOptimizer.onItemUsed(clientPlayer, hand);
        }
    }

    /**
     * Releasing a charged item: this is the exact moment vanilla fires a bow, crossbow or trident, and
     * the player still has their use time left, so the predicted speed matches the real shot.
     */
    @Inject(method = "stopUsingItem", at = @At("HEAD"))
    private void turtle$stopUsingItem(Player player, CallbackInfo ci) {
        if (!(player instanceof LocalPlayer clientPlayer) || !Optimizer.isLocalPlayer(player)) {
            return;
        }
        // getActiveItem() is the stack vanilla is about to fire; the held stack may already have been
        // swapped (hotbar change, item consumed), which is exactly why stopUsingItem was called.
        ItemStack active = clientPlayer.getActiveItem();
        int remaining = clientPlayer.getUseItemRemainingTicks();
        ProjectileOptimizer.onItemReleased(clientPlayer, active, remaining);
    }

    /**
     * Crystal breaking: the explosion is played and the crystal vanishes before the server answered.
     * Vanilla's own handling is skipped so it cannot damage a crystal that is already gone.
     */
    @Inject(method = "attackEntity", at = @At("HEAD"))
    private void turtle$attackEntity(Player player, Entity target, CallbackInfo ci) {
        if (!(target instanceof EndCrystal)) {
            return;
        }
        if (player instanceof LocalPlayer clientPlayer) {
            Optimizer.onAttackEntity(clientPlayer, target);
        }
    }
}
