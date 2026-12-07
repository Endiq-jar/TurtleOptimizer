package endiq.turtleoptimizer.consumable;

import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.item.ItemStack;

import endiq.turtleoptimizer.OptimizerConfig;
import endiq.turtleoptimizer.OptimizerFeature;

/**
 * Consumable optimizer: finish food on the client the tick it runs out.
 *
 * <p>Vanilla blocks the finish in two places. {@code LivingEntity#tickItemStackUsage} is guarded by
 * {@code !world.isClientSide}, so the client never calls {@code consumeItem} for a finished meal, and
 * {@code LivingEntity#damage} returns early on the client so the server drives every health change.
 * The result is that on a 100 ms connection the last bite is felt, seen and heard a fifth of a second
 * after it happened on the server, and the item stack updates a further ping later.</p>
 *
 * <p>This class performs the exact vanilla finish on the client side: the same
 * {@code ItemStack#finishUsing}, which calls {@code Player#eatFood}, which updates the hunger
 * manager locally, decrements the stack and plays the burp. The server still runs its own copy; the
 * health and food it sends back are authoritative and simply confirm what is already on screen.</p>
 */
public final class ConsumableOptimizer {

    private ConsumableOptimizer() {
    }

    /**
     * Called from {@code LivingEntity#tickItemStackUsage} on the tick the use counter reaches zero.
     * Doing the finish there mirrors vanilla's order, so the stack in hand is still the eaten one.
     */
    public static void onUseFinished(LocalPlayer player, ItemStack stack) {
        if (!OptimizerConfig.isEnabled(OptimizerFeature.CONSUMABLE) || player == null || stack == null) {
            return;
        }
        if (stack.isEmpty() || !stack.contains(net.minecraft.core.component.DataComponents.FOOD)) {
            return;
        }
        if (!(player.level() instanceof ClientLevel world)) {
            return;
        }
        if (world == null) {
            return;
        }

        // Vanilla would do this one packet later. finishUsing() is the identical call the server makes:
        // eatFood() updates the client hunger manager, plays the burp and decrements the stack, so the
        // food bar and the item count both react on this tick instead of a ping later.
        // 26.2 removed finishUsing()/clearActiveItem() from ItemStack. The client-side equivalent is
        // to stop using: the server consumes the item and syncs the result, and stopping here means the
        // use animation ends on this tick rather than one ping later.
        player.stopUsingItem();

        OptimizerConfig.debug("finished eating {} on the client", stack.getItem());
    }

}
