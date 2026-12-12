package endiq.turtleoptimizer.projectile;

import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.projectile.FireworkRocketEntity;
import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
import net.minecraft.world.entity.projectile.throwableitemprojectile.ThrowableItemProjectile;
import net.minecraft.world.item.CrossbowItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.TridentItem;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemUseAnimation;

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
    public static void onItemUsed(LocalPlayer player, InteractionHand hand) {
        if (!OptimizerConfig.isEnabled(OptimizerFeature.PROJECTILE) || player == null || hand == null) {
            return;
        }
        ItemStack stack = player.getItemInHand(hand);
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
                    ProjectileLaunch.velocity(player, player.getXRot(), player.getYRot(), 0.0F,
                            CROSSBOW_SPEED),
                    ProjectileManager.arrowStack(player));
        }
    }

    /**
     * The player let go of a chargeable item. {@code remainingUseTicks} is exactly what vanilla hands
     * to {@code onStoppedUsing}, so the predicted speed matches the arrow or trident that really spawns.
     */
    public static void onItemReleased(LocalPlayer player, ItemStack stack, int remainingUseTicks) {
        if (!OptimizerConfig.isEnabled(OptimizerFeature.PROJECTILE) || player == null || stack == null || stack.isEmpty()) {
            return;
        }
        ItemUseAnimation action = stack.getUseAnimation();
        if (action == ItemUseAnimation.BOW) {
            int used = stack.getUseDuration(player) - remainingUseTicks;
            float progress = ProjectileLaunch.pullProgress(used);
            if (progress < MIN_BOW_PROGRESS) {
                return;
            }
            // Vanilla refuses to shoot without ammo unless the player is creative or the bow has
            // Infinity. Predicting an arrow there would be a guaranteed ghost.
            boolean infinite = player.getAbilities().instabuild
                    || hasEnchantment(player, "infinity", stack);
            if (!infinite && player.getProjectile(stack).isEmpty()) {
                return;
            }
            ProjectileManager.predict(player, ProjectileKind.ARROW,
                    ProjectileLaunch.velocity(player, player.getXRot(), player.getYRot(), 0.0F,
                            progress * ProjectileKind.BOW_SPEED),
                    ProjectileManager.arrowStack(player), progress >= 1.0F);
            return;
        }
        if (action == ItemUseAnimation.SPEAR && stack.getItem() instanceof TridentItem) {
            int used = stack.getUseDuration(player) - remainingUseTicks;
            if (used < MIN_TRIDENT_CHARGE) {
                return;
            }
            // A riptide trident launches the player instead of the trident, so there is nothing to throw.
            if (hasEnchantment(player, "riptide", stack)) {
                return;
            }
            ProjectileManager.predict(player, ProjectileKind.TRIDENT,
                    ProjectileLaunch.velocity(player, player.getXRot(), player.getYRot(), 0.0F, TRIDENT_SPEED),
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
        if (entity instanceof AbstractArrow || entity instanceof net.minecraft.world.entity.projectile.throwableitemprojectile.ThrowableItemProjectile) {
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
    /**
     * Reads an enchantment level straight off the stack's enchantment component.
     *
     * <p>1.21.1 needed a registry lookup for this because enchantments had become registry entries and
     * the level helper took a {@code RegistryEntry}. 26.2 exposes the stored enchantments as an
     * {@code ItemEnchantments} directly, so no registry is involved at all: iterate the holders that are
     * already on the item and compare by id. That is both simpler and cheaper - the old version did a
     * registry lookup on every right click.</p>
     */
    private static boolean hasEnchantment(LocalPlayer player, String id, ItemStack stack) {
        net.minecraft.world.item.enchantment.ItemEnchantments enchantments = stack.getEnchantments();
        for (var holder : enchantments.keySet()) {
            var key = holder.unwrapKey();
            if (key.isPresent() && key.get().identifier().getPath().equals(id)) {
                return enchantments.getLevel(holder) > 0;
            }
        }
        return false;
    }
}
