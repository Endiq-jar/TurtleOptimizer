package endiq.turtleoptimizer;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.minecraft.client.KeyMapping;

import endiq.turtleoptimizer.gui.OptimizerScreen;

/**
 * Mod entrypoint for 26.4.
 *
 * <p>26.4 renames: {@code KeyBinding} is {@code KeyMapping}, {@code KeyBindingHelper} is
 * {@code KeyMappingHelper}, {@code InputUtil} is {@code InputConstants}, {@code MinecraftClient} is
 * {@code Minecraft}. The construction call is byte-for-byte the same shape, which is why the build
 * config is the hard part of this port rather than the mod code.</p>
 */
public class TurtleOptimizer implements ClientModInitializer {

    /**
     * Constructed inside the initialiser, not in a field initialiser: keys have to be registered after
     * the client's options exist, and doing it in a static initialiser is how a mod crashes only on some
     * launch orders.
     *
     * <p>Left unbound by default. Silently taking a key is how a mod collides with someone's sprint key,
     * so it is bound deliberately in Options > Controls.</p>
     */
    private static KeyMapping openSettings;

    @Override
    public void onInitializeClient() {
        OptimizerConfig.load();

        openSettings = KeyMappingHelper.registerKeyMapping(new KeyMapping(
                "key.turtleoptimizer.settings",
                InputConstants.Type.KEYSYM,
                InputConstants.UNKNOWN.getValue(),
                KeyMapping.Category.MISC));

        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            // Drain the queue: a press could otherwise be seen twice on a slow tick.
            while (openSettings.consumeClick()) {
                // 26.2 moved screen management onto the Gui object: client.gui.screen() and
                // client.gui.setScreen(..), not bare client.screen / client.setScreen(..).
                if (client.gui.screen() == null) {
                    client.gui.setScreen(new OptimizerScreen(null));
                }
            }
        });
    }
}
