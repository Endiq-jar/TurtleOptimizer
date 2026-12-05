package endiq.turtleoptimizer;

/**
 * Every optimizer this mod ships, so the config can switch them on and off individually and the
 * debug log can name them.
 *
 * <p>Each constant maps to one {@link OptimizerConfig} flag. The order is the order they are documented
 * in the README.</p>
 */
public enum OptimizerFeature {

    ANCHOR("anchorOptimizer", "respawn anchors explode and beds blow up the moment you click"),
    CRYSTAL("crystalOptimizer", "crystals place and break the moment you click"),
    PROJECTILE("projectileOptimizer", "pearls, snowballs, eggs, potions, arrows and tridents fly instantly"),
    FIREWORK("fireworkOptimizer", "elytra fireworks spawn the instant you use one"),
    XP_BOTTLE("xpBottleOptimizer", "experience bottles fly and splash immediately"),
    POTION("potionOptimizer", "splash and lingering potions burst where they land, instantly"),
    CONSUMABLE("consumableOptimizer", "food is eaten on the client tick it finishes"),
    TOTEM("totemOptimizer", "totem pops instantly with no flicker, and ghost totems are prevented"),
    TOTEM_ANTI_GHOST("totemAntiGhost", "sends extra updates so a totem never ghosts"),
    HIT("hitOptimizer", "hits register on the tick you click, without the extra reach"),
    PVP("pvpOptimizer", "attack swings are not dropped by the client cooldown"),
    MACE("maceOptimizer", "smash attacks land instantly (see README: no mace in 1.19.2)"),
    INPUT("inputOptimizer", "your movement is sent to the server sooner"),
    /** Item use is not throttled by the client's 4 tick local repeat. */
    ITEM_USE("itemUseOptimizer", "using items is not throttled by the client's local repeat delay"),
    /**
     * Frame time: decorative particles are dropped, informational ones are kept.
     *
     * <p>Unlike every other optimizer this one is about the frame budget rather than latency, which is
     * why it is the last entry and why it is the only one that changes what you see.</p>
     */
    RENDER("renderOptimizer", "CPvP frame time: decorative particles are dropped, gameplay ones are kept");

    private final String configKey;
    private final String description;

    OptimizerFeature(String configKey, String description) {
        this.configKey = configKey;
        this.description = description;
    }

    public String configKey() {
        return this.configKey;
    }

    public String description() {
        return this.description;
    }
}
