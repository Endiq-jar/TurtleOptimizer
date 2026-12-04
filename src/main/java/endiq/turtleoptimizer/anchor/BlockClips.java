package endiq.turtleoptimizer.anchor;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.util.math.BlockPos;

import endiq.turtleoptimizer.OptimizerConfig;
import endiq.turtleoptimizer.OptimizerFeature;

import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Positions whose collision the client is pretending does not exist.
 *
 * <p>This is the technique the HCsCR mod uses for anchors and beds. Removing the block outright is the
 * most responsive option but it is also the most visible if the server disagrees. Clipping keeps the
 * block <em>visible</em> while making it non solid for the local player only, so you can walk through an
 * anchor or a bed the moment you click it, before the server has even processed the click.</p>
 *
 * <p>Clips are removed when the server sends the real block state for that position, and they expire on
 * their own after a few seconds so a missed update cannot leave an invisible wall behind.</p>
 */
public final class BlockClips {

    /** How long a clip survives without server confirmation. */
    private static final long CLIP_LIFETIME_MS = 5_000L;

    private static final Map<BlockPos, Long> CLIPS = new LinkedHashMap<>();

    private BlockClips() {
    }

    /** Make this position non solid for the local player. */
    public static void addClip(BlockPos pos) {
        if (pos == null || !OptimizerConfig.isEnabled(OptimizerFeature.ANCHOR)) {
            return;
        }
        CLIPS.put(pos.toImmutable(), System.currentTimeMillis() + CLIP_LIFETIME_MS);
        OptimizerConfig.debug("clipped collision at {}", pos);
    }

    /** The server told us the real state here, stop pretending. */
    public static void removeClip(BlockPos pos) {
        if (pos != null) {
            CLIPS.remove(pos);
        }
    }

    /**
     * Should the collision shape of this position be reported as empty?
     *
     * <p>Only ever true for the local player, and only while the entry is fresh. Every other entity in
     * the world (and the integrated server, should one be running) still sees the real shape.</p>
     */
    public static boolean shouldClip(BlockPos pos) {
        if (pos == null || CLIPS.isEmpty()) {
            return false;
        }
        Long expiry = CLIPS.get(pos);
        if (expiry == null) {
            return false;
        }
        if (System.currentTimeMillis() > expiry) {
            CLIPS.remove(pos);
            return false;
        }
        return MinecraftClient.getInstance().player != null;
    }

    /** Drop expired clips. Called once per client tick. */
    public static void tick() {
        if (CLIPS.isEmpty()) {
            return;
        }
        long now = System.currentTimeMillis();
        Iterator<Map.Entry<BlockPos, Long>> iterator = CLIPS.entrySet().iterator();
        while (iterator.hasNext()) {
            if (now > iterator.next().getValue()) {
                iterator.remove();
            }
        }
        // A world change invalidates every position we were tracking.
        ClientWorld world = MinecraftClient.getInstance().world;
        if (world == null) {
            CLIPS.clear();
        }
    }

    public static void reset() {
        CLIPS.clear();
    }

    public static int size() {
        return CLIPS.size();
    }
}
