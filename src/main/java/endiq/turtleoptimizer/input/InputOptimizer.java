package endiq.turtleoptimizer.input;


import endiq.turtleoptimizer.OptimizerConfig;
import endiq.turtleoptimizer.OptimizerFeature;

/**
 * Input optimizer: get your movement to the server sooner.
 *
 * <p>Vanilla sends movement packets from {@code ClientPlayerEntity#sendMovementPackets}, once per tick,
 * and only when the position changed by more than {@code 2.0E-4} squared, or when twenty ticks passed.
 * That threshold exists to save bandwidth on standing players. For a player who is actually moving it
 * means the first tick of a strafe can be swallowed, and the server's view of you lags a tick behind
 * your own - which during a fight is exactly the tick that decides whether a hit connects.</p>
 *
 * <p>Lowering the threshold means small movements (starting a strafe, a knockback jitter, stepping off
 * a block) are reported immediately instead of being batched up. It does not add packets while you
 * stand still: the second condition ({@code 20} ticks since the last packet) is untouched, and a still
 * player sends nothing because both deltas are zero.</p>
 */
public final class InputOptimizer {

    /** Vanilla's threshold is {@code square(2.0E-4)} = 4.0E-8; this is twenty times tighter. */
    private static final double TIGHT_THRESHOLD = 2.0E-9;
    /** Vanilla's own threshold, so the fallback path can reproduce it exactly. */
    public static final double VANILLA_THRESHOLD = 4.0E-8;

    private InputOptimizer() {
    }

    /**
     * The <em>squared</em> threshold a position delta has to beat to be worth a packet.
     *
     * <p>Vanilla compares against {@link #VANILLA_THRESHOLD} (which is {@code square(2.0E-4)}, since the
     * delta is already squared); with the optimizer on the bar is twenty times lower, so small movements
     * are reported instead of being batched up. Vanilla's twenty tick keepalive is a separate condition
     * and is never touched.</p>
     */
    public static double squaredThreshold() {
        return OptimizerConfig.isEnabled(OptimizerFeature.INPUT) ? TIGHT_THRESHOLD : VANILLA_THRESHOLD;
    }
}
