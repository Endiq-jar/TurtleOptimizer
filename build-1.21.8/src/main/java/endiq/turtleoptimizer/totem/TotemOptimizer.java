package endiq.turtleoptimizer.totem;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityStatuses;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;

import endiq.turtleoptimizer.Aggression;
import endiq.turtleoptimizer.OptimizerConfig;
import endiq.turtleoptimizer.OptimizerFeature;

/**
 * Totem optimizer: pop the totem the instant it is consumed, and never let it ghost.
 *
 * <p>Three separate problems are solved here.</p>
 *
 * <p><b>Ghosting.</b> A totem is only consumed in {@code LivingEntity#tryUseTotem}, which runs in
 * {@code LivingEntity#damage} after the {@code world.isClient} early return, so the client never sees
 * its own totem disappear. The stack stays in the hotbar until the server's health packet arrives and
 * replaces the inventory contents, which is the familiar "totem ghost": you pop, you keep seeing a
 * totem you no longer have, and clicking it does nothing.</p>
 *
 * <p><b>Latency.</b> The particles, the sound and the floating totem are played from
 * {@code onEntityStatus} a full round trip after the pop.</p>
 *
 * <p><b>Flicker.</b> Dropping the stack locally before the server confirms can otherwise make the item
 * blink back for a frame when an inventory update races the health packet.</p>
 *
 * <p>This class does the whole pop locally and remembers it, so the server's late status packet can be
 * swallowed instead of replaying the effects a second time.</p>
 */
public final class TotemOptimizer {

    private static long lastPopMillis = Long.MIN_VALUE;
    private static int lastPopSlot = -1;
    private static ItemStack poppedStack = ItemStack.EMPTY;
    private static int remainingPops;

    private TotemOptimizer() {
    }

    /**
     * Called when the client's health drops to what would be lethal while a totem is held.
     *
     * <p>Deliberately conservative: it only runs when the health update actually reaches the client,
     * never speculatively, because popping a totem that the server did not consume would be a desync
     * that makes the item reappear under your cursor.</p>
     */
    public static void onHealthUpdate(float health) {
        if (!OptimizerConfig.isEnabled(OptimizerFeature.TOTEM)) {
            return;
        }
        MinecraftClient client = MinecraftClient.getInstance();
        ClientPlayerEntity player = client.player;
        if (player == null || health > 0.0F) {
            return;
        }
        if (player.isDead() || !player.isAlive()) {
            return;
        }
        int slot = findTotemSlot(player);
        if (slot < 0) {
            return;
        }
        // The server already consumed it (it sent the health packet that got us here), so mirror that
        // locally: drop the stack now instead of waiting for the inventory update.
        ItemStack stack = player.getInventory().getStack(slot);
        poppedStack = stack.copy();
        poppedStack.setCount(1);
        stack.decrement(1);
        lastPopSlot = slot;
        playEffects(player);
        lastPopMillis = System.currentTimeMillis();
        if (OptimizerConfig.isEnabled(OptimizerFeature.TOTEM_ANTI_GHOST)) {
            // Send extra movement packets so the server has a fresh position for us before its own
            // inventory sync lands. This is what stops the totem flickering back into the hotbar.
            remainingPops = Aggression.totemExtraUpdates();
        }
        OptimizerConfig.debug("totem popped locally from slot {}", slot);
    }

    /**
     * The server told everyone about a totem use. When this client already played it, the duplicate
     * particle burst and sound are dropped so the totem cannot appear to pop twice.
     */
    public static boolean handleServerTotemStatus(Entity entity, byte status) {
        if (status != EntityStatuses.USE_TOTEM_OF_UNDYING) {
            return false;
        }
        if (!OptimizerConfig.isEnabled(OptimizerFeature.TOTEM)) {
            return false;
        }
        MinecraftClient client = MinecraftClient.getInstance();
        if (client.player == null || entity != client.player) {
            return false;
        }
        if (isRecentPop()) {
            OptimizerConfig.debug("swallowed the server's late totem status");
            return true;
        }
        return false;
    }

    /**
     * Called once per client tick. Once a pop happened, the extra movement updates are requested for a
     * few ticks; the movement mixin reads {@link #wantsExtraUpdate()} to decide whether to send one.
     */
    public static void tick() {
        if (remainingPops > 0) {
            remainingPops--;
        }
    }

    public static boolean wantsExtraUpdate() {
        return remainingPops > 0;
    }

    public static boolean isRecentPop() {
        return System.currentTimeMillis() - lastPopMillis <= Aggression.totemMemoryMillis();
    }

    /** Reset on world change so a pop from one server never leaks into the next. */
    public static void reset() {
        lastPopMillis = Long.MIN_VALUE;
        lastPopSlot = -1;
        poppedStack = ItemStack.EMPTY;
        remainingPops = 0;
    }

    private static int findTotemSlot(ClientPlayerEntity player) {
        // Prefer the selected slot: that is the one vanilla consumes first and the one the player sees.
        int selected = player.getInventory().getSelectedSlot();
        if (player.getInventory().getStack(selected).isOf(Items.TOTEM_OF_UNDYING)) {
            return selected;
        }
        for (int slot = 0; slot < 9; slot++) {
            if (player.getInventory().getStack(slot).isOf(Items.TOTEM_OF_UNDYING)) {
                return slot;
            }
        }
        return -1;
    }

    /**
     * The exact effects {@code ClientPlayNetworkHandler#onEntityStatus} plays for a totem: the emitter
     * burst, the chime and the floating item. Playing them here is what makes the pop feel instant.
     */
    private static void playEffects(ClientPlayerEntity player) {
        MinecraftClient client = MinecraftClient.getInstance();
        ClientWorld world = player.clientWorld;
        if (world == null) {
            return;
        }
        client.particleManager.addEmitter(player, ParticleTypes.TOTEM_OF_UNDYING, 30);
        // World.playSound always takes an Entity first, and a totem pop should be attributed to the
        // player who used it. The no-Entity overload that our 1.21.1 source relied on is on ClientWorld
        // only, and it is not what a totem pop wants anyway.
        world.playSound(player, player.getX(), player.getY(), player.getZ(), SoundEvents.ITEM_TOTEM_USE,
                SoundCategory.PLAYERS, 1.0F, 1.0F);
        client.gameRenderer.showFloatingItem(poppedStack);
    }
}
