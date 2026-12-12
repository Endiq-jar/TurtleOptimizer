package walksy.optimizer;

import com.mojang.datafixers.util.Pair;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.entity.effect.StatusEffect;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.item.FoodComponent;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.item.PotionItem;
import net.minecraft.potion.PotionUtil;
import net.minecraft.util.UseAction;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.Map;
import java.util.Set;

/** Speeds the local vanilla eat/drink path and predicts consumable effects until server correction. */
public final class ConsumableOptimizer {
    private record EffectSnapshot(StatusEffectInstance copy, int duration, int amplifier,
                                  boolean ambient, boolean particles, boolean icon) {
        static EffectSnapshot of(StatusEffectInstance effect) {
            return new EffectSnapshot(new StatusEffectInstance(effect), effect.getDuration(),
                    effect.getAmplifier(), effect.isAmbient(), effect.shouldShowParticles(), effect.shouldShowIcon());
        }

        boolean matches(StatusEffectInstance effect) {
            return effect != null && effect.getDuration() == duration && effect.getAmplifier() == amplifier
                    && effect.isAmbient() == ambient && effect.shouldShowParticles() == particles
                    && effect.shouldShowIcon() == icon;
        }

        StatusEffectInstance restore(long age) {
            int left = Math.max(0, copy.getDuration() - (int) Math.min(age, Integer.MAX_VALUE));
            return left == 0 ? null : new StatusEffectInstance(copy.getEffectType(), left, copy.getAmplifier(),
                    copy.isAmbient(), copy.shouldShowParticles(), copy.shouldShowIcon());
        }
    }

    private record Finish(ItemStack stack, Map<StatusEffect, EffectSnapshot> before,
                          float health, float absorption, long tick) {}
    private record Grant(StatusEffectInstance installed, long expires) {}
    private record Removal(EffectSnapshot old, long expires, long started) {}
    private record InstantHealth(float health, float absorption, float predictedHealth,
                                 float predictedAbsorption, long expires) {}

    private final OptimizerConfig config;
    private final Map<StatusEffect, Grant> predictedEffects = new HashMap<>();
    private final Map<StatusEffect, Removal> predictedRemovals = new HashMap<>();
    private final Set<InstantHealth> predictedInstantHealth = new HashSet<>();
    private ClientPlayerEntity player;
    private Finish finishing;
    private long tick;

    ConsumableOptimizer(OptimizerConfig config) {
        this.config = config;
    }

    public boolean shouldCompleteNow(ClientPlayerEntity current) {
        if (!config.instantConsumables() || current == null || !current.isAlive()
                || current.isSpectator() || !current.isUsingItem()) return false;
        ItemStack stack = current.getActiveItem();
        if (stack.isEmpty() || stack.isOf(Items.CHORUS_FRUIT)) return false;
        UseAction action = stack.getUseAction();
        return action == UseAction.EAT || action == UseAction.DRINK;
    }

    private void bind(ClientPlayerEntity current) {
        if (player != current) {
            predictedEffects.clear();
            predictedRemovals.clear();
            predictedInstantHealth.clear();
            finishing = null;
            player = current;
        }
    }

    /** Called immediately before vanilla consumes the locally active item. */
    public void beforeFinish(ClientPlayerEntity current) {
        bind(current);
        if (!shouldTrack(current)) {
            finishing = null;
            return;
        }
        ItemStack stack = current.getActiveItem();
        if (stack.isEmpty() || stack.isOf(Items.CHORUS_FRUIT)) {
            finishing = null;
            return;
        }
        Map<StatusEffect, EffectSnapshot> before = new HashMap<>();
        for (StatusEffectInstance active : current.getStatusEffects()) {
            before.put(active.getEffectType(), EffectSnapshot.of(active));
        }
        finishing = new Finish(stack.copy(), before, current.getHealth(), current.getAbsorptionAmount(), tick);
    }

    /** Called after vanilla's one normal finishUsing invocation. */
    public void afterFinish(ClientPlayerEntity current) {
        if (current != player || finishing == null) return;
        Finish finish = finishing;
        finishing = null;
        if (!current.isAlive()) return;

        // Some item implementations apply instant effects locally while others only do so on the
        // server. Detect vanilla's local result first so health effects are never applied twice.
        boolean instantAlreadyApplied = current.getHealth() != finish.health()
                || current.getAbsorptionAmount() != finish.absorption();
        if (finish.stack().getItem() instanceof PotionItem) {
            for (StatusEffectInstance effect : PotionUtil.getPotionEffects(finish.stack())) {
                predictEffect(current, finish, effect, !instantAlreadyApplied);
            }
        }
        FoodComponent food = finish.stack().getItem().getFoodComponent();
        if (food != null) {
            for (Pair<StatusEffectInstance, Float> entry : food.getStatusEffects()) {
                if (current.getRandom().nextFloat() < entry.getSecond()) {
                    predictEffect(current, finish, entry.getFirst(), !instantAlreadyApplied);
                }
            }
        }

        if (finish.stack().isOf(Items.MILK_BUCKET)) {
            for (StatusEffect effect : finish.before().keySet()) predictRemoval(current, finish, effect);
        } else if (finish.stack().isOf(Items.HONEY_BOTTLE)) {
            predictRemoval(current, finish, net.minecraft.entity.effect.StatusEffects.POISON);
        }

        if (current.getHealth() != finish.health() || current.getAbsorptionAmount() != finish.absorption()) {
            predictedInstantHealth.add(new InstantHealth(finish.health(), finish.absorption(), current.getHealth(),
                    current.getAbsorptionAmount(), tick + config.timeoutTicks()));
        }
    }

    private boolean shouldTrack(ClientPlayerEntity current) {
        return config.instantConsumables() && current != null && current.getWorld().isClient && current.isAlive();
    }

    private void predictEffect(ClientPlayerEntity current, Finish finish, StatusEffectInstance effect,
                               boolean predictInstant) {
        StatusEffect type = effect.getEffectType();
        // If vanilla already installed it, keep vanilla's result and avoid a duplicate application.
        if (finish.before().containsKey(type) || current.hasStatusEffect(type)) return;
        if (type.isInstant()) {
            if (predictInstant) type.applyInstantEffect(null, null, current, effect.getAmplifier(), 1.0D);
            return;
        }
        StatusEffectInstance prediction = new StatusEffectInstance(effect);
        if (current.addStatusEffect(prediction, null)) {
            StatusEffectInstance installed = current.getStatusEffect(type);
            if (installed != null) predictedEffects.put(type, new Grant(installed, tick + config.timeoutTicks()));
        }
    }

    private void predictRemoval(ClientPlayerEntity current, Finish finish, StatusEffect type) {
        EffectSnapshot previous = finish.before().get(type);
        if (previous == null) return;
        StatusEffectInstance active = current.getStatusEffect(type);
        if (active != null && !previous.matches(active)) return;
        if (active != null) current.removeStatusEffect(type);
        if (!current.hasStatusEffect(type)) {
            predictedRemovals.put(type, new Removal(previous, tick + config.timeoutTicks(), tick));
        }
    }

    public void tick(MinecraftClient client) {
        ClientPlayerEntity current = client.player;
        bind(current);
        tick++;
        if (finishing != null && finishing.tick() < tick) finishing = null;
        if (current == null) return;

        Iterator<Map.Entry<StatusEffect, Grant>> grants = predictedEffects.entrySet().iterator();
        while (grants.hasNext()) {
            var entry = grants.next();
            Grant grant = entry.getValue();
            if (grant.expires() <= tick) {
                if (current.getStatusEffect(entry.getKey()) == grant.installed()) {
                    current.removeStatusEffect(entry.getKey());
                }
                grants.remove();
            }
        }

        Iterator<Map.Entry<StatusEffect, Removal>> removals = predictedRemovals.entrySet().iterator();
        while (removals.hasNext()) {
            var entry = removals.next();
            Removal removal = entry.getValue();
            if (removal.expires() <= tick) {
                if (!current.hasStatusEffect(entry.getKey())) {
                    StatusEffectInstance restore = removal.old().restore(tick - removal.started());
                    if (restore != null) current.addStatusEffect(restore, null);
                }
                removals.remove();
            }
        }

        predictedInstantHealth.removeIf(prediction -> {
            if (prediction.expires() > tick) return false;
            if (current.getHealth() == prediction.predictedHealth()
                    && current.getAbsorptionAmount() == prediction.predictedAbsorption()) {
                current.setHealth(prediction.health());
                current.setAbsorptionAmount(prediction.absorption());
            }
            return true;
        });
    }

    /** A server effect update or removal settles any prediction for this effect. */
    public void effectConfirmed(ClientPlayerEntity current, StatusEffect effect) {
        if (current != player) return;
        predictedEffects.remove(effect);
        predictedRemovals.remove(effect);
        // Any server-side effect update confirms the consumable transition that may have changed
        // absorption or health; do not later roll that confirmed result back.
        predictedInstantHealth.clear();
    }

    /** Health packets settle instant-effect predictions and prevent rolling back later combat damage. */
    public void healthConfirmed() {
        predictedInstantHealth.clear();
    }
}
