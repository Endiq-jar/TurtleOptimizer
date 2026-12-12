package walksy.optimizer;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.entity.effect.StatusEffect;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;

import java.util.ArrayList;
import java.util.List;

public final class TotemOptimizer {
    private final OptimizerConfig config;
    private final List<StatusEffectInstance> temporary = new ArrayList<>(3);
    private ClientPlayerEntity player;
    private TotemWindow window = new TotemWindow();

    TotemOptimizer(OptimizerConfig config) {
        this.config = config;
    }

    private boolean bind(ClientPlayerEntity current) {
        if (current != null && !current.isAlive()) current = null;
        if (player != current) {
            removePredictions();
            player = current;
            window = new TotemWindow();
        }
        return player != null;
    }

    void endTick(MinecraftClient client) {
        if (!bind(client.player)) return;
        if (window.tick()) removePredictions();
        // Also catches hotbar scrolling and in-place changes not initiated by a slot click.
        if (config.totemAntiGhost() && (observeHands() || window.refreshDue())) refresh();
    }

    public void inventoryChanged(ClientPlayerEntity current) {
        if (config.totemAntiGhost() && bind(current) && observeHands()) refresh();
    }

    private boolean observeHands() {
        return window.observe(totem(player.getMainHandStack()), totem(player.getOffHandStack()));
    }

    private static ItemStack totem(ItemStack stack) {
        return stack.isOf(Items.TOTEM_OF_UNDYING) ? stack : null;
    }

    private void refresh() {
        var main = totem(player.getMainHandStack());
        var off = totem(player.getOffHandStack());
        if (main != null) main.setBobbingAnimationTime(0);
        if (off != null) off.setBobbingAnimationTime(0);
        // Re-read vanilla's current stacks. Never replay a click, change revisions or write a saved slot.
        player.getInventory().markDirty();
        player.currentScreenHandler.sendContentUpdates();
        if (player.currentScreenHandler != player.playerScreenHandler) player.playerScreenHandler.sendContentUpdates();
    }

    public void activate(ClientPlayerEntity current) {
        if (!config.instantTotems() || !bind(current)) return;
        removePredictions();
        window.activate(config.timeoutTicks(), player.getHealth(), player.getAbsorptionAmount());
        // Vanilla 1.19.2 may deliver effect packets before status 35. Never replace a confirmed effect.
        predict(StatusEffects.REGENERATION, 900, 1);
        predict(StatusEffects.ABSORPTION, 100, 1);
        predict(StatusEffects.FIRE_RESISTANCE, 800, 0);
        if (config.totemAntiGhost()) {
            observeHands();
            refresh();
        }
    }

    private void predict(StatusEffect effect, int duration, int amplifier) {
        if (player.hasStatusEffect(effect)) return;
        var instance = new StatusEffectInstance(effect, duration, amplifier);
        player.setStatusEffect(instance, null);
        temporary.add(instance);
    }

    private void removePredictions() {
        for (var instance : temporary) {
            var type = instance.getEffectType();
            // A subsequent vanilla effect packet replaces the instance, even for identical values.
            if (player.getStatusEffect(type) == instance) player.removeStatusEffectInternal(type);
        }
        temporary.clear();
    }

    public void healthConfirmed() {
        window.healthConfirmed();
    }

    public void absorptionConfirmed() {
        window.absorptionConfirmed();
    }

    public boolean previewHealth(ClientPlayerEntity current) {
        return player == current && current.isAlive() && window.previewHealth(current.getHealth());
    }

    public boolean previewAbsorption(ClientPlayerEntity current) {
        return player == current && current.isAlive() && window.previewAbsorption(current.getAbsorptionAmount());
    }
}
