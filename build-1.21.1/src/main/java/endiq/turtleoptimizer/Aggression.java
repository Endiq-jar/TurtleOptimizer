package endiq.turtleoptimizer;

/**
 * The tuning values that change with {@link OptimizerConfig#level}.
 *
 * <p>Identical numbers to the 1.19.2 module. Every value here only changes <em>how long the client
 * waits</em> or <em>how often it talks to the server</em>, never <em>what</em> is predicted, so raising
 * the level cannot make the mod predict something the server would not do.</p>
 */
public final class Aggression {

    private Aggression() {
    }

    /** How long a local block change is kept before the server's silence is taken as a contradiction. */
    public static long ghostExpiryMillis() {
        return switch (OptimizerConfig.level) {
            case OptimizerConfig.NORMAL -> 10_000L;
            case OptimizerConfig.AGGRESSIVE -> 20_000L;
            default -> 30_000L;
        };
    }

    /** How long a predicted projectile may exist without being confirmed by the server. */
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

    /** The squared movement threshold for sending a position packet. */
    public static double movementThresholdSq() {
        return switch (OptimizerConfig.level) {
            case OptimizerConfig.NORMAL -> 4.0E-8;
            case OptimizerConfig.AGGRESSIVE -> 2.0E-9;
            default -> 0.0D;
        };
    }

    /** Extra movement packets sent in the ticks after a totem pop. */
    public static int totemExtraUpdates() {
        return switch (OptimizerConfig.level) {
            case OptimizerConfig.NORMAL -> 0;
            case OptimizerConfig.AGGRESSIVE -> 3;
            default -> 6;
        };
    }

    /** How many decorative particles may be alive before new ones are refused. */
    public static int decorationBudget() {
        return switch (OptimizerConfig.level) {
            case OptimizerConfig.NORMAL -> 1200;
            case OptimizerConfig.AGGRESSIVE -> 800;
            default -> 500;
        };
    }

    /** How far decoration may appear, squared. Never applies to an essential particle. */
    public static double decorationDistanceSq() {
        return switch (OptimizerConfig.level) {
            case OptimizerConfig.NORMAL -> 24.0D * 24.0D;
            case OptimizerConfig.AGGRESSIVE -> 20.0D * 20.0D;
            default -> 12.0D * 12.0D;
        };
    }

    /** Minimum gap between blast particles, in milliseconds. Sound is never throttled. */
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
