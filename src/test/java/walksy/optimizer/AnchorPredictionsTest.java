package walksy.optimizer;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

final class AnchorPredictionsTest {
    static void run() {
        assert AnchorMode.parse("full") == AnchorMode.FULL;
        assert AnchorMode.parse("invalid") == AnchorMode.VISUAL;
        assert AnchorMode.parse("collision") == AnchorMode.COLLISION;
        assert AnchorMode.parse("off") == AnchorMode.OFF;
        overlay();
        trace();
    }

    private static void overlay() {
        var overlay = new AnchorOverlay<Integer, Object>();
        var anchor = new Object();
        var dirt = new Object();
        overlay.begin(0, new HashMap<>(Map.of(0, anchor)), 3);
        var initial = overlay.changes();
        overlay.expand(0, Map.of(1, dirt, 2, dirt));
        overlay.begin(3, new HashMap<>(Map.of(3, anchor, 2, dirt)), 3);
        assert overlay.changes().size() == 4;
        assert initial.size() == 1; // Worker snapshot is immutable across updates.
        overlay.confirmTerrain(0);
        assert overlay.changes().equals(Map.of(0, anchor, 2, dirt, 3, anchor));
        overlay.update(0);
        overlay.tick(p -> p == 3 ? anchor : new Object());
        assert !overlay.pending(0) && overlay.changes().equals(Map.of(3, anchor));
        overlay.tick(p -> anchor);
        overlay.begin(3, new HashMap<>(Map.of(3, anchor)), 3);
        overlay.tick(p -> anchor);
        assert overlay.changes().isEmpty() && !overlay.pending(3);
        overlay.begin(0, new HashMap<>(Map.of(1, dirt)), 12);
        overlay.confirmTerrain(0);
        assert overlay.changes().isEmpty();
        overlay.begin(0, new HashMap<>(Map.of(0, anchor)), 12);
        overlay.finish(0);
        assert overlay.changes().isEmpty();
        overlay.begin(0, new HashMap<>(Map.of(0, anchor)), 12);
        overlay.clear();
        assert overlay.changes().isEmpty() && overlay.changes() == null;
    }

    private static void trace() {
        int[] reads = {0};
        AnchorBlast.trace(new AnchorBlast.Terrain() {
            @Override
            public float resistance(int x, int y, int z) {
                reads[0]++;
                return -1;
            }

            @Override
            public void affected(int x, int y, int z) {
                throw new AssertionError("air must never be marked as destroyed");
            }
        });
        assert reads[0] > 0 && reads[0] < 39_208;
        assert reads[0] <= AnchorBlast.CELL_COUNT - 1; // Shared ray cells are sampled once.

        Set<Integer> affected = new HashSet<>();
        AnchorBlast.trace(new AnchorBlast.Terrain() {
            @Override
            public float resistance(int x, int y, int z) {
                assert Math.abs(x) <= 9 && Math.abs(y) <= 9 && Math.abs(z) <= 9;
                assert x != 0 || y != 0 || z != 0;
                if (x == 1) return 1200; // A resistant wall shields everything behind it.
                if (x == 2 || x == -1) return 0.5f;
                return -1;
            }

            @Override
            public void affected(int x, int y, int z) {
                affected.add(x);
            }
        });
        assert affected.equals(Set.of(-1));
    }
}
