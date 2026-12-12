package walksy.optimizer;

final class ExplosionRebuildsTest {
    static void run() {
        var rebuilds = new ExplosionRebuilds();
        rebuilds.mark(0, 64, 0);
        assert rebuilds.defer(0, 64, 0);
        assert rebuilds.defer(13, 77, -13);
        assert !rebuilds.defer(14, 64, 0);
        assert !rebuilds.defer(0, 78, 0);
        assert rebuilds.deferSection(-16, 64, 0); // The section intersects the outer blast edge.
        assert !rebuilds.deferSection(-32, 64, 0);
        rebuilds.tick();
        assert rebuilds.defer(8, 64, 8);
        rebuilds.tick();
        assert rebuilds.defer(0, 64, 0);
        rebuilds.tick();
        assert !rebuilds.defer(0, 64, 0);

        rebuilds.mark(100, 64, 0);
        rebuilds.tick();
        rebuilds.mark(0, 64, 0);
        rebuilds.tick();
        rebuilds.tick();
        assert rebuilds.defer(0, 64, 0); // Newer event remains active.
        assert !rebuilds.defer(100, 64, 0); // Older event expired first.

        rebuilds.clear();
        assert !rebuilds.defer(100, 64, 0);
        rebuilds.mark(0, 64, 0);
        for (int i = 1; i <= 64; i++) rebuilds.mark(i * 100, 64, 0);
        assert !rebuilds.defer(0, 64, 0); // Bounded storage under long chains.
        assert rebuilds.defer(6400, 64, 0);
    }
}
