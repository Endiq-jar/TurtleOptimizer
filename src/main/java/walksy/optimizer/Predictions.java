package walksy.optimizer;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.Map;
import java.util.function.Consumer;

/** Client-thread state. Positions compare by value, but a hit applies to one entity instance only. */
final class Predictions<P, E> {
    private record Placement<E>(E visual, long expiry) {}
    private record Sound<P>(P pos, long expiry) {}
    private final Map<P, Placement<E>> placements = new HashMap<>();
    private final Map<E, Long> hidden = new IdentityHashMap<>();
    private final ArrayList<Sound<P>> sounds = new ArrayList<>();
    private final int timeout;
    private long tick;

    Predictions(int timeout) {
        this.timeout = timeout;
    }

    void clear() {
        placements.clear();
        hidden.clear();
        sounds.clear();
    }

    void tick() {
        tick++;
        hidden.values().removeIf(expiry -> expiry <= tick);
        sounds.removeIf(sound -> sound.expiry <= tick);
        placements.values().removeIf(p -> p.expiry <= tick);
    }

    boolean pending(P pos) {
        return placements.containsKey(pos);
    }

    void place(P pos, E visual) {
        placements.putIfAbsent(pos, new Placement<>(visual, tick + timeout));
    }

    E confirm(P pos) {
        Placement<E> placed = placements.remove(pos);
        return placed == null ? null : placed.visual;
    }

    void forEachVisual(Consumer<E> visitor) {
        for (Placement<E> placement : placements.values()) {
            if (placement.visual != null) visitor.accept(placement.visual);
        }
    }

    boolean hidden(E entity) {
        return hidden.containsKey(entity);
    }

    boolean hide(E entity) {
        return hidden.putIfAbsent(entity, tick + timeout) == null;
    }

    void unload(E entity) {
        hidden.remove(entity);
    }

    void expectSound(P pos) {
        sounds.add(new Sound<>(pos, tick + timeout));
    }

    boolean expectsSound(P pos) {
        return sounds.stream().anyMatch(sound -> sound.pos.equals(pos));
    }

    boolean consumeSound(P pos) {
        for (int i = 0; i < sounds.size(); i++) {
            if (sounds.get(i).pos.equals(pos)) {
                sounds.remove(i);
                return true;
            }
        }
        return false;
    }
}
