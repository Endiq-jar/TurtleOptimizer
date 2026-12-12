package walksy.optimizer;

import java.util.HashMap;
import java.util.Map;
import java.util.function.Function;

/** One temporary mask per ignition. No saved block is ever written back into the world. */
final class AnchorOverlay<P, S> {
    private record Blast<P, S>(Map<P, S> cells, long expiry) {}
    private final Map<P, Blast<P, S>> active = new HashMap<>();
    private long tick;
    private boolean dirty;

    boolean isEmpty() {
        return active.isEmpty();
    }

    boolean pending(P center) {
        return active.containsKey(center);
    }

    void begin(P center, Map<P, S> cells, int lifetime) {
        if (active.putIfAbsent(center, new Blast<>(cells, tick + lifetime)) == null) dirty = true;
    }

    void expand(P center, Map<P, S> cells) {
        var blast = active.get(center);
        if (blast != null && !cells.isEmpty()) {
            blast.cells.putAll(cells);
            dirty = true;
        }
    }

    void update(P pos) {
        // Even an unchanged state can be the server rejecting a prediction.
        for (var blast : active.values()) {
            if (blast.cells.remove(pos) != null) dirty = true;
        }
    }

    void confirmTerrain(P center) {
        // The anchor itself may arrive in a separate block update after the explosion list.
        var blast = active.get(center);
        if (blast == null) return;
        if (!blast.cells.containsKey(center)) {
            finish(center);
        } else {
            if (blast.cells.keySet().removeIf(pos -> !pos.equals(center))) dirty = true;
        }
    }

    void finish(P center) {
        if (active.remove(center) != null) dirty = true;
    }

    void clear() {
        if (!active.isEmpty()) dirty = true;
        active.clear();
    }

    void tick(Function<P, S> current) {
        tick++;
        var iterator = active.values().iterator();
        while (iterator.hasNext()) {
            var blast = iterator.next();
            if (tick >= blast.expiry || blast.cells.isEmpty()) {
                iterator.remove();
                dirty = true;
            } else if (blast.cells.entrySet().removeIf(cell -> current.apply(cell.getKey()) != cell.getValue())) {
                dirty = true;
            }
        }
    }

    // Published only on changes. Overlapping blasts retain independent lifetimes.
    Map<P, S> changes() {
        if (!dirty) return null;
        dirty = false;
        Map<P, S> snapshot = new HashMap<>();
        for (var blast : active.values()) snapshot.putAll(blast.cells);
        return java.util.Collections.unmodifiableMap(snapshot);
    }
}
