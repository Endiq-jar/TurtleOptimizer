package walksy.optimizer;

import java.util.Arrays;

/** Small, short-lived explosion windows used to keep nearby mesh rebuilds off the render thread. */
public final class ExplosionRebuilds {
    private static final int RADIUS = 13;
    private record Area(int x, int y, int z, long expires) {
        boolean nearBlock(int bx, int by, int bz) {
            return Math.abs(bx - x) <= RADIUS && Math.abs(by - y) <= RADIUS
                    && Math.abs(bz - z) <= RADIUS;
        }

        boolean overlapsSection(int sx, int sy, int sz) {
            return x >= sx - RADIUS && x <= sx + 15 + RADIUS
                    && y >= sy - RADIUS && y <= sy + 15 + RADIUS
                    && z >= sz - RADIUS && z <= sz + 15 + RADIUS;
        }
    }

    private final Area[] recent = new Area[64];
    private int next;
    private long tick;

    void tick() {
        tick++;
    }

    void clear() {
        Arrays.fill(recent, null);
        next = 0;
    }

    public void mark(int x, int y, int z) {
        recent[next] = new Area(x, y, z, tick + 3);
        next = (next + 1) % recent.length;
    }

    /** Inputs are block coordinates, as used by WorldRenderer.scheduleChunkRender. */
    public boolean defer(int x, int y, int z) {
        int i = next;
        for (int n = 0; n < recent.length; n++) {
            if (--i < 0) i = recent.length - 1;
            Area area = recent[i];
            if (area == null || area.expires <= tick) break;
            if (area.nearBlock(x, y, z)) return true;
        }
        return false;
    }

    /** Inputs are the minimum block coordinates of a 16x16x16 render section. */
    public boolean deferSection(int x, int y, int z) {
        int i = next;
        for (int n = 0; n < recent.length; n++) {
            if (--i < 0) i = recent.length - 1;
            Area area = recent[i];
            if (area == null || area.expires <= tick) break;
            if (area.overlapsSection(x, y, z)) return true;
        }
        return false;
    }
}
