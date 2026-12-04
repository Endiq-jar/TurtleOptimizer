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
    XP_BOTTLE("xpBottleOptimizer", "experience bottles fly and give orbs immediately"),
    POTION("potionOptimizer", "splash and lingering potions burst where they land, instantly"),
    CONSUMABLE("consumableOptimizer", "food is eaten on the client tick it finishes"),
    TOTEM("totemOptimizer", "totem pops instantly with no flicker, and ghost totems are prevented"),
    HIT("hitOptimizer", "hits register on the tick you click, without the extra reach"),
    PVP("pvpOptimizer", "attack swings are not dropped by the client cooldown"),
    MACE("maceOptimizer", "smash attacks land instantly (see README: no mace in 1.19.2)"),
    INPUT("inputOptimizer", "your movement is sent to the server sooner"),
    /** Not a prediction: a quality of life helper that prevents the totem flicker from ghosting. */
    TOTEM_ANTI_GHOST("totemAntiGhost", "sends extra updates so a totem never ghosts");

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
