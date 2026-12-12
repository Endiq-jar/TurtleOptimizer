package walksy.optimizer;

import java.util.Arrays;

/** Client-thread-only terrain estimate. Ray geometry is identical for every anchor. */
final class AnchorBlast {
    interface Terrain {
        // Relative block coordinates. Negative resistance denotes air.
        float resistance(int x, int y, int z);
        void affected(int x, int y, int z);
    }

    private static final float POWER = 5.0f * 1.3f;
    private static final float DECAY = 0.225f;
    private static final int SAMPLES = (int) Math.ceil(POWER / DECAY);
    private static final int RADIUS = (int) Math.ceil(SAMPLES * 0.3);
    private static final int SIDE = 2 * RADIUS + 1;
    static final int CELL_COUNT = SIDE * SIDE * SIDE;
    private static final int CENTER = index(0, 0, 0);
    private static final short[][] RAYS = rays();
    private final float[] resistance = new float[CELL_COUNT];
    private final boolean[] affected = new boolean[resistance.length];

    static int index(int x, int y, int z) {
        return ((x + RADIUS) * SIDE + y + RADIUS) * SIDE + z + RADIUS;
    }

    private static short[][] rays() {
        short[][] rays = new short[16 * 16 * 16 - 14 * 14 * 14][SAMPLES];
        int i = 0;
        for (int x = -15; x <= 15; x += 2) {
            for (int y = -15; y <= 15; y += 2) {
                for (int z = -15; z <= 15; z += 2) {
                    if (Math.max(Math.abs(x), Math.max(Math.abs(y), Math.abs(z))) != 15) continue;
                    double scale = 0.3 / Math.sqrt(x * x + y * y + z * z);
                    double bx = 0.5, by = 0.5, bz = 0.5;
                    for (int n = 0; n < SAMPLES; n++) {
                        rays[i][n] = (short) index((int) Math.floor(bx), (int) Math.floor(by), (int) Math.floor(bz));
                        bx += x * scale;
                        by += y * scale;
                        bz += z * scale;
                    }
                    i++;
                }
            }
        }
        return rays;
    }

    static void trace(Terrain terrain) {
        new AnchorBlast().run(terrain);
    }

    private void run(Terrain terrain) {
        Arrays.fill(resistance, Float.NaN);
        Arrays.fill(affected, false);
        resistance[CENTER] = -1;
        for (short[] ray : RAYS) {
            float power = POWER;
            for (int cell : ray) {
                if (cell == CENTER) {
                    power -= DECAY;
                    continue;
                }
                float value = resistance[cell];
                if (Float.isNaN(value)) {
                    value = terrain.resistance(cell / (SIDE * SIDE) - RADIUS,
                            cell / SIDE % SIDE - RADIUS, cell % SIDE - RADIUS);
                    resistance[cell] = value;
                }
                // Repeated samples still attenuate the ray, but never repeat a world lookup.
                if (value >= 0) {
                    power -= (value + 0.3f) * 0.3f;
                    if (power > 0 && !affected[cell]) {
                        affected[cell] = true;
                        terrain.affected(cell / (SIDE * SIDE) - RADIUS,
                                cell / SIDE % SIDE - RADIUS, cell % SIDE - RADIUS);
                    }
                }
                power -= DECAY;
                if (power <= 0) break;
            }
        }
    }
}
