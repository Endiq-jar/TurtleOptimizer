package endiq.turtleoptimizer;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import org.lwjgl.glfw.GLFW;

import endiq.turtleoptimizer.gui.OptimizerScreen;

/**
 * Mod entrypoint.
 *
 * <p>Loads the config and registers the settings key. The key is how the fourteen optimizers are
 * actually reachable in game: without it the only way to change anything is to hand edit a properties
 * file, which is not something a mod should ask of anyone.</p>
 */
public class TurtleOptimizer implements ClientModInitializer {

    /**
     * The settings key.
     *
     * <p>Constructed inside {@code onInitializeClient} rather than in a field initialiser: keybinds have
     * to be registered after the client's options exist, and doing this in a static initialiser is how
     * you get a crash that only shows up on some launch orders.</p>
     *
     * <p>Left unbound by default. Stealing a key silently is how a mod ends up conflicting with someone's
     * sprint key, so it is bound deliberately in Options > Controls instead.</p>
     */
    private static KeyBinding openSettings;

    @Override
    public void onInitializeClient() {
        OptimizerConfig.load();

        openSettings = KeyBindingHelper.registerKeyBinding(new KeyBinding(
                "key.turtleoptimizer.settings",
                InputUtil.Type.KEYSYM,
                GLFW.GLFW_KEY_UNKNOWN,
                "category.turtleoptimizer"));

        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            // Drain the queue: a press could otherwise be seen twice on a slow tick.
            while (openSettings.wasPressed()) {
                if (client.currentScreen == null) {
                    client.setScreen(new OptimizerScreen(null));
                }
            }
        });
    }
}
