package walksy.optimizer;

import java.util.Locale;

public enum AnchorMode {
    OFF, VISUAL, COLLISION, FULL;

    static AnchorMode parse(String name) {
        try {
            return valueOf(name.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException badMode) {
            return VISUAL;
        }
    }
}
