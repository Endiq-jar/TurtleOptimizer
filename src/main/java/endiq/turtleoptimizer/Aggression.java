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

    /** How long a clipped block stays non solid if the server never sends its state. */
    public static long clipLifetimeMillis() {
        return switch (OptimizerConfig.level) {
            case OptimizerConfig.NORMAL -> 5_000L;
            case OptimizerConfig.AGGRESSIVE -> 8_000L;
            default -> 12_000L;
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

    /** How long a totem pop is remembered so the server's echo is not replayed. */
    public static long totemMemoryMillis() {
        return switch (OptimizerConfig.level) {
            case OptimizerConfig.NORMAL -> 4_000L;
            case OptimizerConfig.AGGRESSIVE -> 6_000L;
            default -> 8_000L;
        };
    }
}
