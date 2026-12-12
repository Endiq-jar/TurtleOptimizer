package walksy.optimizer;

/** Pure timing rule for client-side eat and drink predictions. */
final class ConsumableWindow {
    private ConsumableWindow() {}

    static int fastForward(int remainingTicks, boolean enabled, boolean consumable) {
        if (!enabled || !consumable || remainingTicks <= 1) return remainingTicks;
        return 1;
    }
}
