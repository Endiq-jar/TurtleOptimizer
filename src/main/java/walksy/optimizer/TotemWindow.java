package walksy.optimizer;

/** Short, client-tick bounded feedback. Stack identity catches same-item server replacements. */
final class TotemWindow {
    private Object mainTotem;
    private Object offTotem;
    private int refreshes;
    private int popTicks;
    private boolean healthPending;
    private boolean absorptionPending;
    private float initialHealth;
    private float initialAbsorption;

    boolean observe(Object main, Object off) {
        if (main == mainTotem && off == offTotem) return false;
        mainTotem = main;
        offTotem = off;
        refreshes = 2;
        return true;
    }

    boolean refreshDue() {
        if (refreshes == 0) return false;
        refreshes--;
        return true;
    }

    void activate(int ticks, float health, float absorption) {
        popTicks = ticks;
        initialHealth = health;
        initialAbsorption = absorption;
        healthPending = absorptionPending = true;
        refreshes = 2;
    }

    void healthConfirmed() {
        healthPending = false;
    }

    void absorptionConfirmed() {
        absorptionPending = false;
    }

    boolean previewHealth(float current) {
        if (current != initialHealth) healthConfirmed();
        return healthPending;
    }

    boolean previewAbsorption(float current) {
        if (current != initialAbsorption) absorptionConfirmed();
        return absorptionPending;
    }

    boolean tick() {
        if (popTicks == 0 || --popTicks > 0) return false;
        healthPending = absorptionPending = false;
        return true;
    }
}
