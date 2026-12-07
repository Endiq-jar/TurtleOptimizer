package endiq.turtleoptimizer.world;

import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;

import endiq.turtleoptimizer.Aggression;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;

/**
 * Keeps track of block states this mod changed locally while the server still has the old state
 * ("ghost blocks").
 *
 * <p>Vanilla only removes a respawn anchor on the server, so the block stays visible for a whole
 * round trip after you blow it up. The anchor optimizer writes the predicted state here, and
 * everything is restored when the server catches up, when we leave the world, or as a safety net
 * after the expiry in {@link Aggression#ghostExpiryMillis()} milliseconds.</p>
 */
public final class GhostWorld {


    private static ClientLevel trackedWorld;
    private static final Map<BlockPos, Entry> ENTRIES = new HashMap<>();

    private GhostWorld() {
    }

    /** The block as the server knows it, which may differ from the locally rendered one. */
    public static BlockState serverState(ClientLevel world, BlockPos pos) {
        if (world == null || pos == null) {
            return air();
        }
        syncWorld(world);
        Entry entry = ENTRIES.get(pos);
        return entry != null ? entry.original : world.getBlockState(pos);
    }

    /**
     * Change a block locally and remember what it looked like for the server.
     *
     * @param reportAs when vanilla later interacts with {@code pos} the server should be told about
     *                 this position instead, because the server still has the real block there
     */
    public static void set(ClientLevel world, BlockPos pos, BlockState state, BlockPos reportAs) {
        if (world == null || pos == null || state == null) {
            return;
        }
        syncWorld(world);
        BlockPos key = pos.toImmutable();
        Entry entry = ENTRIES.computeIfAbsent(key, p -> new Entry(world.getBlockState(p)));
        if (reportAs != null) {
            entry.reportAs = reportAs.toImmutable();
        }
        // Cheap write: this is a guess the server will confirm, so it must not pay for a full
        // lighting + neighbour update pass that will be repeated when the real state arrives.
        LocalBlockWriter.set(world, key, state);
    }

    /** Where the server should think we clicked when the client clicked {@code pos}. */
    public static BlockPos logicalPos(ClientLevel world, BlockPos pos) {
        if (world == null || pos == null) {
            return pos;
        }
        syncWorld(world);
        Entry entry = ENTRIES.get(pos);
        return entry != null && entry.reportAs != null ? entry.reportAs : pos;
    }

    /** The server told us the truth about this position, stop overriding it. */
    public static void reconcile(BlockPos pos) {
        if (pos != null) {
            ENTRIES.remove(pos);
        }
    }

    public static void reset() {
        ENTRIES.clear();
        trackedWorld = null;
    }

    public static int size() {
        return ENTRIES.size();
    }

    /** Air, for readability at call sites. */
    public static BlockState air() {
        return Blocks.AIR.getDefaultState();
    }

    /** Called every client tick: drops predictions the server never confirmed. */
    public static void tick() {
        ClientLevel world = Minecraft.getInstance().level;
        syncWorld(world);
        if (world == null || ENTRIES.isEmpty()) {
            return;
        }
        long now = System.currentTimeMillis();
        Iterator<Map.Entry<BlockPos, Entry>> iterator = ENTRIES.entrySet().iterator();
        while (iterator.hasNext()) {
            Map.Entry<BlockPos, Entry> mapEntry = iterator.next();
            if (now - mapEntry.getValue().touched > Aggression.ghostExpiryMillis()) {
                LocalBlockWriter.set(world, mapEntry.getKey(), mapEntry.getValue().original);
                iterator.remove();
            }
        }
    }

    /**
     * A different client world (dimension change, respawn) means the old ghost blocks are gone;
     * forget them instead of writing into a dead world.
     */
    private static void syncWorld(ClientLevel world) {
        if (world != trackedWorld) {
            trackedWorld = world;
            ENTRIES.clear();
        }
    }

    private static final class Entry {
        private final BlockState original;
        private BlockPos reportAs;
        private final long touched;

        private Entry(BlockState original) {
            this.original = original;
            this.touched = System.currentTimeMillis();
        }
    }
}
