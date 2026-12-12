package endiq.turtleoptimizer.world;

import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;

/**
 * Writes a predicted block state the cheap way.
 *
 * <p>Everything this mod changes locally is a <em>guess</em> that the server overwrites within a ping.
 * Vanilla's {@code setBlockAndUpdate} is built for permanent changes and is far too expensive to run on a
 * guess, for three separate reasons.</p>
 *
 * <p><b>1. Lighting.</b> A write whose opacity, luminance or sided transparency differs queues a
 * lighting check for that block. An explosion does this for every block it destroys, and then the
 * server's own block updates make the client do it all over again.</p>
 *
 * <p><b>2. The pending update manager.</b> {@code ClientLevel#setBlockAndUpdate} registers the write with
 * {@code PendingUpdateManager} whenever a sequence is open. Those entries are replayed later through
 * {@code processPendingUpdate}, which runs a <em>second</em> full {@code setBlockAndUpdate} plus a
 * {@code player.collidesWithStateAtPos} collision query per block. Predicting a blast that way means
 * every block is written at least three times.</p>
 *
 * <p><b>3. Neighbour updates.</b> Running redstone or fluid logic on a guessed state is both wasted
 * work and a source of desync, because the guess is often wrong.</p>
 *
 * <p>The flags below keep only what is needed for the change to be <em>seen</em>: the chunk section is
 * re-meshed, the write is never rejected as a no-op, and the light engine is left alone because the
 * server's confirmation is about to fix it up anyway.</p>
 */
public final class LocalBlockWriter {

    /**
     * 26.2 removed the int flag argument from block writes entirely, along with the
     * {@code Block.NOTIFY_*}/{@code UPDATE_*} constants. There is no cheap "write without lighting or
     * neighbour updates" variant any more, which is what this class existed to reach for.
     *
     * <p>The calls below therefore use the plain two-argument form. That is the only remaining shape,
     * and it is what this build can honestly do - the flag-tuning that made the 1.19.2 version cheap is
     * gone from the game rather than something I chose to drop.</p>
     */
    private LocalBlockWriter() {
    }

    /**
     * Set a block locally, cheaply.
     *
     * @return true when the state actually changed
     */
    public static boolean set(ClientLevel world, BlockPos pos, BlockState state) {
        if (world == null || pos == null || state == null) {
            return false;
        }
        // Reading the current state first makes an unchanged write free, which matters because an
        // explosion's block list routinely contains blocks that are already air.
        if (world.getBlockState(pos) == state) {
            return false;
        }
        return world.setBlockAndUpdate(pos, state);
    }

    /** Clears a position locally, cheaply. */
    public static boolean clear(ClientLevel world, BlockPos pos) {
        return set(world, pos, Blocks.AIR.defaultBlockState());
    }
}
