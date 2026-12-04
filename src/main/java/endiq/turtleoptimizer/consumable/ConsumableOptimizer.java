package endiq.turtleoptimizer.consumable;

import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.item.ItemStack;

import endiq.turtleoptimizer.OptimizerConfig;
import endiq.turtleoptimizer.OptimizerFeature;

/**
 * Consumable optimizer: finish food on the client the tick it runs out.
 *
 * <p>Vanilla blocks the finish in two places. {@code LivingEntity#tickItemStackUsage} is guarded by
 * {@code !world.isClient}, so the client never calls {@code consumeItem} for a finished meal, and
 * {@code LivingEntity#damage} returns early on the client so the server drives every health change.
 * The result is that on a 100 ms connection the last bite is felt, seen and heard a fifth of a second
 * after it happened on the server, and the item stack updates a further ping later.</p>
 *
 * <p>This class performs the exact vanilla finish on the client side: the same
 * {@code ItemStack#finishUsing}, which calls {@code PlayerEntity#eatFood}, which updates the hunger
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
    public static void onUseFinished(ClientPlayerEntity player, ItemStack stack) {
        if (!OptimizerConfig.isEnabled(OptimizerFeature.CONSUMABLE) || player == null || stack == null) {
            return;
        }
        if (stack.isEmpty() || !stack.getItem().isFood()) {
            return;
        }
        ClientWorld world = player.clientWorld;
        if (world == null) {
            return;
        }

        // Vanilla would do this one packet later. finishUsing() is the identical call the server makes:
        // eatFood() updates the client hunger manager, plays the burp and decrements the stack, so the
        // food bar and the item count both react on this tick instead of a ping later.
        ItemStack remaining = stack.finishUsing(world, player);
        if (remaining != stack) {
            player.setStackInHand(player.getActiveHand(), remaining);
        }
        player.clearActiveItem();

        OptimizerConfig.debug("finished eating {} on the client", stack.getItem());
    }

    /**
     * True when this stack is a food item that will actually finish on this client tick, used by the
     * mixin to decide whether to take over from vanilla.
     */
    public static boolean isFinishingFood(ItemStack stack, boolean clientWorld) {
        if (!OptimizerConfig.isEnabled(OptimizerFeature.CONSUMABLE) || stack == null || stack.isEmpty()) {
            return false;
        }
        return clientWorld && stack.getItem().isFood();
    }

}
