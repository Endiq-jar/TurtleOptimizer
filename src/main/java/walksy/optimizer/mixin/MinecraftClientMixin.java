package walksy.optimizer.mixin;

import net.minecraft.block.Blocks;
import net.minecraft.block.RespawnAnchorBlock;
import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.decoration.EndCrystalEntity;
import net.minecraft.item.Items;
import net.minecraft.util.hit.EntityHitResult;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import walksy.optimizer.WorldContext;

import static walksy.optimizer.WalksyCrystalOptimizer.getOptimizer;

@Mixin(MinecraftClient.class)
abstract class MinecraftClientMixin {
    @Shadow private int itemUseCooldown;
    @Shadow private int attackCooldown;
    @Shadow private void doItemUse() { throw new AssertionError(); }
    @Shadow private boolean doAttack() { throw new AssertionError(); }
    @Unique private boolean turtle$attacked;

    @Unique
    private static boolean turtle$ready(MinecraftClient client) {
        return client.world != null && client.interactionManager != null && client.currentScreen == null
                && client.player != null && client.player.isAlive() && !client.player.isSpectator()
                && !client.player.isUsingItem() && client.getCameraEntity() == client.player;
    }

    @Inject(method = "handleInputEvents", at = @At("HEAD"))
    private void prepareInput(CallbackInfo ci) {
        turtle$attacked = false;
        MinecraftClient client = (MinecraftClient) (Object) this;
        if (!turtle$ready(client)) return;
        var config = getOptimizer().config;
        var pos = WorldContext.targetBlock(client);
        if (config.fastInput() && client.crosshairTarget instanceof EntityHitResult hit
                && hit.getEntity() instanceof EndCrystalEntity) {
            attackCooldown = 0;
        }
        if (pos == null || !client.options.useKey.isPressed()) return;
        if (config.fastInput() && WorldContext.crystalBase(client, pos)) {
            itemUseCooldown = 0;
        } else if (config.anchorsEnabled() && !client.player.isSneaking()) {
            var state = client.world.getBlockState(pos);
            if (state.isOf(Blocks.RESPAWN_ANCHOR) && state.get(RespawnAnchorBlock.CHARGES) > 0
                    && !RespawnAnchorBlock.isNether(client.world) && (state.get(RespawnAnchorBlock.CHARGES) == 4 || !client.player.isHolding(Items.GLOWSTONE))
                    && !getOptimizer().waitingForExplosion(pos)) {
                itemUseCooldown = 0;
            }
        }
    }

    @Unique
    private static boolean turtle$protectBase(MinecraftClient client) {
        var pos = WorldContext.targetBlock(client);
        return getOptimizer().config.fastInput() && turtle$ready(client) && WorldContext.crystalBase(client, pos)
                && (client.options.useKey.isPressed() || getOptimizer().pending(pos));
    }

    @Inject(method = "doAttack", at = @At("HEAD"), cancellable = true)
    private void recordClick(CallbackInfoReturnable<Boolean> cir) {
        turtle$attacked = true;
        MinecraftClient client = (MinecraftClient) (Object) this;
        if (turtle$protectBase(client) || (client.crosshairTarget instanceof EntityHitResult hit
                && getOptimizer().hidden(hit.getEntity()))) cir.setReturnValue(false);
    }

    @Inject(method = "doItemUse", at = @At("HEAD"), cancellable = true)
    private void skipPendingPlacement(CallbackInfo ci) {
        MinecraftClient client = (MinecraftClient) (Object) this;
        if (!getOptimizer().config.fastInput() || !turtle$ready(client)) return;
        var pos = WorldContext.targetBlock(client);
        if ((WorldContext.crystalBase(client, pos) && getOptimizer().pending(pos))
                || (client.crosshairTarget instanceof EntityHitResult hit && getOptimizer().hidden(hit.getEntity()))) {
            ci.cancel();
        }
    }

    @Inject(method = "handleBlockBreaking", at = @At("HEAD"), cancellable = true)
    private void protectBase(boolean breaking, CallbackInfo ci) {
        MinecraftClient client = (MinecraftClient) (Object) this;
        if (breaking && turtle$protectBase(client)) {
            client.interactionManager.cancelBlockBreaking();
            ci.cancel();
        }
    }

    @Inject(method = "handleInputEvents", at = @At("TAIL"))
    private void heldAttack(CallbackInfo ci) {
        MinecraftClient client = (MinecraftClient) (Object) this;
        if (!getOptimizer().config.fastInput() || !turtle$ready(client)
                || !(client.crosshairTarget instanceof EntityHitResult hit)
                || !(hit.getEntity() instanceof EndCrystalEntity crystal) || !crystal.isAlive()) return;
        // A click already goes through vanilla doAttack. Only repeat it on subsequent held ticks.
        if (!turtle$attacked && client.options.attackKey.isPressed() && !getOptimizer().hidden(crystal)) {
            doAttack();
        }
        if (!getOptimizer().hidden(crystal) || !client.options.useKey.isPressed() || !WorldContext.holdingCrystal(client)) return;
        // Re-run vanilla targeting so another entity or an obstruction still wins over the base.
        client.gameRenderer.updateTargetedEntity(1.0F);
        if (WorldContext.crystalBase(client, WorldContext.targetBlock(client))) doItemUse();
    }
}
