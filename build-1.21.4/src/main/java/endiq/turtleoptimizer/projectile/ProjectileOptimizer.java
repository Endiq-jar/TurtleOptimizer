package endiq.turtleoptimizer.projectile;

import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.enchantment.EnchantmentHelper;
import net.minecraft.enchantment.Enchantments;
import net.minecraft.entity.Entity;
import net.minecraft.entity.projectile.FireworkRocketEntity;
import net.minecraft.entity.projectile.PersistentProjectileEntity;
import net.minecraft.entity.projectile.thrown.ThrownEntity;
import net.minecraft.item.CrossbowItem;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.item.TridentItem;
import net.minecraft.util.Hand;
import net.minecraft.item.consume.UseAction;

import endiq.turtleoptimizer.OptimizerConfig;
import endiq.turtleoptimizer.OptimizerFeature;

/**
 * Turns vanilla item use into a local projectile.
 *
 * <p>Right clicking a throwable (<b>pearl</b>, snowball, egg, experience bottle, splash or lingering
 * potion) spawns the entity in vanilla's server branch only, so the client version of {@code use} is a
 * perfect place to predict it. Bows, crossbows and tridents spawn on release instead, so they are
 * predicted from the release hook using the exact charge progress vanilla used.</p>
 */
public final class ProjectileOptimizer {

    /** Shortest bow draw vanilla will fire; anything less than 0.1 progress is dropped. */
    private static final float MIN_BOW_PROGRESS = 0.1F;
    /** Minimum trident charge time in ticks. */
    private static final int MIN_TRIDENT_CHARGE = 10;
    /** Vanilla throws a trident at 2.5 blocks a tick (riptide throws are skipped, see below). */
    private static final double TRIDENT_SPEED = 2.5D;
    /** A crossbow bolt leaves the bow at 3.15 blocks a tick. */
    private static final double CROSSBOW_SPEED = 3.15D;

    private ProjectileOptimizer() {
    }

    /**
     * Right click with {@code hand}. Vanilla already ran {@code Item#use} for that hand on the client
     * (which throws nothing, because the throw lives in the server branch), so anything that throws
     * instantly is predicted here.
     */
    public static void onItemUsed(ClientPlayerEntity player, Hand hand) {
        if (!OptimizerConfig.isEnabled(OptimizerFeature.PROJECTILE) || player == null || hand == null) {
            return;
        }
        ItemStack stack = player.getStackInHand(hand);
        if (stack.isEmpty()) {
            return;
        }
        ProjectileKind kind = ProjectileKind.forThrownItem(stack.getItem());
        if (kind != null) {
            ItemStack visual = stack.copy();
            visual.setCount(1);
            ProjectileManager.predictThrow(player, kind, kind.speed(), visual, kind.roll());
            return;
        }
        // An elytra firework is a different kind of prediction: the real entity is spawned locally.
        if (stack.getItem() == Items.FIREWORK_ROCKET) {
            FireworkOptimizer.onItemUsed(player, stack);
            return;
        }
        // Unlike the bow, a charged crossbow fires on the initial right click.
        if (stack.getItem() instanceof CrossbowItem && CrossbowItem.isCharged(stack)) {
            ProjectileManager.predict(player, ProjectileKind.CROSSBOW_ARROW,
                    ProjectileLaunch.velocity(player, player.getPitch(), player.getYaw(), 0.0F,
                            CROSSBOW_SPEED),
                    ProjectileManager.arrowStack(player));
        }
    }

    /**
     * The player let go of a chargeable item. {@code remainingUseTicks} is exactly what vanilla hands
     * to {@code onStoppedUsing}, so the predicted speed matches the arrow or trident that really spawns.
     */
    public static void onItemReleased(ClientPlayerEntity player, ItemStack stack, int remainingUseTicks) {
        if (!OptimizerConfig.isEnabled(OptimizerFeature.PROJECTILE) || player == null || stack == null || stack.isEmpty()) {
            return;
        }
        UseAction action = stack.getUseAction();
        if (action == UseAction.BOW) {
            int used = stack.getMaxUseTime(player) - remainingUseTicks;
            float progress = ProjectileLaunch.pullProgress(used);
            if (progress < MIN_BOW_PROGRESS) {
                return;
            }
            // Vanilla refuses to shoot without ammo unless the player is creative or the bow has
            // Infinity. Predicting an arrow there would be a guaranteed ghost.
            boolean infinite = player.getAbilities().creativeMode
                    || hasEnchantment(player, "infinity", stack);
            if (!infinite && player.getProjectileType(stack).isEmpty()) {
                return;
            }
            ProjectileManager.predict(player, ProjectileKind.ARROW,
                    ProjectileLaunch.velocity(player, player.getPitch(), player.getYaw(), 0.0F,
                            progress * ProjectileKind.BOW_SPEED),
                    ProjectileManager.arrowStack(player), progress >= 1.0F);
            return;
        }
        if (action == UseAction.SPEAR && stack.getItem() instanceof TridentItem) {
            int used = stack.getMaxUseTime(player) - remainingUseTicks;
            if (used < MIN_TRIDENT_CHARGE) {
                return;
            }
            // A riptide trident launches the player instead of the trident, so there is nothing to throw.
            if (hasEnchantment(player, "riptide", stack)) {
                return;
            }
            ProjectileManager.predict(player, ProjectileKind.TRIDENT,
                    ProjectileLaunch.velocity(player, player.getPitch(), player.getYaw(), 0.0F, TRIDENT_SPEED),
                    stack.copy());
        }
    }

    /**
     * The server spawned a projectile. If a prediction is waiting for it, the two are merged so the
     * flight continues from where the client already drew it instead of snapping back to the hand.
     */
    public static void onServerProjectile(Entity entity) {
        if (!OptimizerConfig.isEnabled(OptimizerFeature.PROJECTILE) || entity == null) {
            return;
        }
        if (entity instanceof PersistentProjectileEntity || entity instanceof ThrownEntity) {
            ProjectileManager.adoptServerProjectile(entity);
            return;
        }
        // Rockets are spawned as the real entity rather than a prediction, so they adopt on their own.
        if (entity instanceof FireworkRocketEntity rocket) {
            FireworkOptimizer.adoptServerRocket(rocket);
        }
    }

    /**
     * Enchantments stopped being constants in 1.21.1: they are registry entries now, and there is no
     * {@code Enchantments.INFINITY} field to read. Look the entry up through the world's registry
     * manager - the same route Fabric's own testmod uses - and treat a missing registry as "not
     * enchanted", which is the safe direction: it suppresses a prediction rather than inventing one.
     */
    private static boolean hasEnchantment(ClientPlayerEntity player, String id, ItemStack stack) {
        // Reading the enchantments off the stack itself, rather than looking the registry up through
        // the world's DynamicRegistryManager. That route changed twice across 1.21.x: get(RegistryKey)
        // is generic over the key's value type, so ENCHANTMENT - which is a key for the registry, not
        // for an entry - returns Object and does not type as a Registry. Going through the component is
        // one stable call, and it is the same data the client already has.
        for (var entry : stack.getEnchantments().getEnchantments()) {
            if (entry.getIdAsString().equals(net.minecraft.util.Identifier.ofVanilla(id).toString())) {
                return true;
            }
        }
        return false;
    }
}
