package endiq.turtleoptimizer;

/**
 * The tuning values that change with {@link OptimizerConfig#level}.
 *
 * <p>Keeping them here instead of scattered through the prediction code means "how hard does the mod
 * push" is one readable table. Every value below only affects <em>how long a client waits</em> or
 * <em>how often it talks to the server</em>. None of them changes what the mod predicts, so raising the
 * level can make predictions live longer and updates more frequent, but it can never make the mod
 * predict something the server would not do.</p>
 */
public final class Aggression {

    private Aggression() {
    }

    /**
     * How long a local block change (an anchor or bed we exploded) is kept before the server's silence
     * is taken as a contradiction.
     *
     * <p>Higher levels wait longer, which means a laggy server does not cause the block to blink back.</p>
     */
    public static long ghostExpiryMillis() {
        return switch (OptimizerConfig.level) {
            case OptimizerConfig.NORMAL -> 10_000L;
            case OptimizerConfig.AGGRESSIVE -> 20_000L;
            default -> 30_000L;
        };
    }

    /** How long a predicted projectile is allowed to exist without being confirmed by the server. */
    public static long projectileLifetimeMillis() {
        return switch (OptimizerConfig.level) {
            case OptimizerConfig.NORMAL -> 5_000L;
            case OptimizerConfig.AGGRESSIVE -> 10_000L;
            default -> 15_000L;
        };
    }

    /** How long a local explosion is remembered so the server's echo can be recognised. */
    public static long explosionMemoryMillis() {
        return switch (OptimizerConfig.level) {
            case OptimizerConfig.NORMAL -> 5_000L;
            case OptimizerConfig.AGGRESSIVE -> 8_000L;
            default -> 12_000L;
        };
    }

    /** How many predictions may be alive at once. */
    public static int maxLiveProjectiles() {
        return switch (OptimizerConfig.level) {
            case OptimizerConfig.NORMAL -> 24;
            case OptimizerConfig.AGGRESSIVE -> 48;
            default -> 96;
        };
    }

    /**
     * The squared movement threshold for sending a position packet.
     *
     * <p>Normal keeps vanilla's own value so the mod is invisible on the wire; the higher levels report
     * ever smaller movements, which is what makes your movement feel immediate.</p>
     */
    public static double movementThresholdSq() {
        return switch (OptimizerConfig.level) {
            case OptimizerConfig.NORMAL -> 4.0E-8;
            case OptimizerConfig.AGGRESSIVE -> 2.0E-9;
            default -> 0.0D;
        };
    }

    /**
     * Extra movement packets sent in the ticks after a totem pop.
     *
     * <p>The extreme level sends one every tick for several ticks, which is the most a client can do
     * without sending packets on a thread the server does not expect.</p>
     */
    public static int totemExtraUpdates() {
        return switch (OptimizerConfig.level) {
            case OptimizerConfig.NORMAL -> 0;
            case OptimizerConfig.AGGRESSIVE -> 3;
            default -> 6;
        };
    }

    /**
     * How many particles may be alive before new decoration is refused.
     *
     * <p>This is the frame-time knob. Because it moves in the same direction as everything else, turning
     * the level up means fewer decorative particles, which is the trade this tier system is for: the
     * higher levels spend a little visual richness to buy latency and frames back.</p>
     */
    public static int decorationBudget() {
        return switch (OptimizerConfig.level) {
            case OptimizerConfig.NORMAL -> 1200;
            case OptimizerConfig.AGGRESSIVE -> 800;
            default -> 500;
        };
    }

    /**
     * How far decoration may still appear, squared.
     *
     * <p>Never applies to a particle the game considers essential, so shrinking this cannot hide a blast
     * or a totem - only scenery.</p>
     */
    public static double decorationDistanceSq() {
        return switch (OptimizerConfig.level) {
            case OptimizerConfig.NORMAL -> 24.0D * 24.0D;
            case OptimizerConfig.AGGRESSIVE -> 20.0D * 20.0D;
            default -> 12.0D * 12.0D;
        };
    }

    /**
     * Minimum gap between blast particles, in milliseconds.
     *
     * <p>The sound always plays; only the visual is throttled. At normal the gap is small enough to be
     * invisible, and at extreme it is deliberately wide because in crystal PvP the blast visual is the
     * thing most likely to cost frames.</p>
     */
    public static long blastParticleIntervalMillis() {
        return switch (OptimizerConfig.level) {
            case OptimizerConfig.NORMAL -> 20L;
            case OptimizerConfig.AGGRESSIVE -> 30L;
            default -> 50L;
        };
    }

    /** How long a totem pop is remembered so the server's echo is not replayed. */
    public static long totemMemoryMillis() {
        return switch (OptimizerConfig.level) {
            case OptimizerConfig.NORMAL -> 4_000L;
            case OptimizerConfig.AGGRESSIVE -> 6_000L;
            default -> 8_000L;
        };
    }
}
