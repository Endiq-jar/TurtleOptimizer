package walksy.optimizer;

import net.minecraft.block.BlockState;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.tag.FluidTags;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.ChunkSectionPos;
import net.minecraft.util.math.Direction;
import net.minecraft.world.World;
import walksy.optimizer.mixin.WorldRendererInvoker;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

public final class AnchorPredictions {
    private final OptimizerConfig config;
    private final AnchorOverlay<BlockPos, BlockState> overlay = new AnchorOverlay<>();
    private final Set<BlockPos> terrainQueue = new HashSet<>();
    private ClientWorld world;
    // Chunk compilation runs off-thread. Never expose mutable prediction state to it.
    private record Mask(ClientWorld world, Map<BlockPos, BlockState> cells) {}
    private volatile Mask mask = new Mask(null, Map.of());

    AnchorPredictions(OptimizerConfig config) {
        this.config = config;
    }

    void tick(MinecraftClient client) {
        if (world != client.world || client.player == null || !client.player.isAlive()) {
            overlay.clear();
            terrainQueue.clear();
            if (world != client.world) {
                world = client.world;
                mask = new Mask(world, Map.of());
            }
        } else if (world != null) {
            overlay.tick(world::getBlockState);
        }
        flush();
    }

    public boolean pending(BlockPos pos) {
        return overlay.pending(pos);
    }

    void begin(BlockPos pos) {
        if (world == null || overlay.pending(pos)) return;
        BlockPos center = pos.toImmutable();
        Map<BlockPos, BlockState> cells = new HashMap<>();
        if (config.anchorMode() != AnchorMode.COLLISION && config.predictAnchorTerrain() && !dampened(center)) {
            terrainQueue.add(center);
        }
        if (config.anchorMode() == AnchorMode.FULL) {
            // Only the opt-in FULL mode changes the anchor. This is inside vanilla's sequenced
            // interactBlock call, so ClientWorld's pending update manager handles correction.
            world.removeBlock(center, false);
        } else {
            cells.put(center, world.getBlockState(center));
        }
        overlay.begin(center, cells, config.timeoutTicks());
        // Collision must change during input. Mesh changes can be batched before the next frame.
        if (config.anchorMode() == AnchorMode.COLLISION) flush();
    }

    // Vanilla has already sent the sequenced interaction. Trace before rendering this tick,
    // not inside onUse where a large terrain scan would delay the real network packet.
    void endTick(MinecraftClient client) {
        if (world != client.world) return;
        for (BlockPos center : terrainQueue) {
            if (!overlay.pending(center)) continue;
            Map<BlockPos, BlockState> cells = new HashMap<>();
            AnchorBlast.trace(new Terrain(center, cells));
            overlay.expand(center, cells);
        }
        terrainQueue.clear();
        flush();
    }

    private boolean dampened(BlockPos center) {
        if (world.getFluidState(center.up()).isIn(FluidTags.WATER)) return true;
        for (Direction side : Direction.Type.HORIZONTAL) {
            BlockPos next = center.offset(side);
            var fluid = world.getFluidState(next);
            if (fluid.isIn(FluidTags.WATER) && (fluid.isStill() || (fluid.getLevel() >= 2
                    && !world.getFluidState(next.down()).isIn(FluidTags.WATER)))) return true;
        }
        return false;
    }

    private final class Terrain implements AnchorBlast.Terrain {
        private final BlockPos center;
        private final Map<BlockPos, BlockState> cells;
        private final BlockPos.Mutable cursor = new BlockPos.Mutable();
        private final BlockState[] cachedStates = new BlockState[AnchorBlast.CELL_COUNT];

        Terrain(BlockPos center, Map<BlockPos, BlockState> cells) {
            this.center = center;
            this.cells = cells;
        }

        @Override
        public float resistance(int x, int y, int z) {
            cursor.set(center, x, y, z);
            var state = world.getBlockState(cursor);
            cachedStates[AnchorBlast.index(x, y, z)] = state;
            if (state.isAir()) return -1;
            return Math.max(state.getBlock().getBlastResistance(), state.getFluidState().getBlastResistance());
        }

        @Override
        public void affected(int x, int y, int z) {
            cursor.set(center, x, y, z);
            var state = cachedStates[AnchorBlast.index(x, y, z)];
            if (state == null) return;
            // Preserve fluids, unbreakable blocks and block-entity renderers/inventories.
            if (!state.hasBlockEntity() && state.getFluidState().isEmpty()
                    && state.getHardness(world, cursor) >= 0) cells.put(cursor.toImmutable(), state);
        }
    }

    public boolean hidden(World source, BlockPos pos, BlockState state) {
        Mask current = mask;
        return config.anchorMode() != AnchorMode.COLLISION && current.world == source
                && !current.cells.isEmpty() && current.cells.get(pos) == state;
    }

    public boolean clipped(BlockPos pos, BlockState state) {
        return config.anchorMode() == AnchorMode.COLLISION && mask.cells.get(pos) == state;
    }

    public void updated(ClientWorld source, BlockPos pos, BlockState state) {
        if (source != world || overlay.isEmpty()) return;
        if (overlay.pending(pos) && !state.isAir()) overlay.finish(pos);
        overlay.update(pos);
        if (config.anchorMode() == AnchorMode.COLLISION) flush();
    }

    public void exploded(BlockPos center) {
        if (!overlay.pending(center)) return;
        terrainQueue.remove(center);
        // Coalesce confirmations with block deltas instead of rebuilding for each packet.
        overlay.confirmTerrain(center);
    }

    private void flush() {
        var next = overlay.changes();
        if (next == null) return;
        var previous = mask.cells;
        mask = new Mask(world, next);
        if (world == null || config.anchorMode() == AnchorMode.COLLISION) return;
        Set<ChunkSectionPos> sections = new HashSet<>();
        previous.forEach((pos, state) -> {
            // Vanilla already dirties sections whose block state actually changed.
            if (next.get(pos) != state && world.getBlockState(pos) == state) mark(sections, pos);
        });
        next.forEach((pos, state) -> {
            if (previous.get(pos) != state) mark(sections, pos);
        });
        var renderer = (WorldRendererInvoker) MinecraftClient.getInstance().worldRenderer;
        for (var section : sections) {
            int x = section.getSectionX(), y = section.getSectionY(), z = section.getSectionZ();
            // scheduleChunkRender expects block coordinates, not chunk-section indices.
            // Predicted masks are cosmetic; false uses vanilla's background chunk worker queue.
            renderer.turtle$schedule((x << 4) + 8, (y << 4) + 8, (z << 4) + 8, false);
        }
    }

    // Adjacent faces can be in another section. Rebuild each touched section only once.
    private static void mark(Set<ChunkSectionPos> sections, BlockPos pos) {
        for (int x = (pos.getX() - 1) >> 4; x <= (pos.getX() + 1) >> 4; x++) {
            for (int y = (pos.getY() - 1) >> 4; y <= (pos.getY() + 1) >> 4; y++) {
                for (int z = (pos.getZ() - 1) >> 4; z <= (pos.getZ() + 1) >> 4; z++) {
                    sections.add(ChunkSectionPos.from(x, y, z));
                }
            }
        }
    }
}
