package endiq.turtleoptimizer.mixin;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import endiq.turtleoptimizer.Optimizer;

/**
 * The client's own lifecycle hooks: one tick to expire stale predictions, and the two world-teardown
 * paths that used to be a {@code disconnect} on the world.
 *
 * <p>In the Yarn names this mod was written against, {@code ClientWorld#disconnect} existed and was
 * shadowed into a mixin on the world. In 26.2 the world has no such method - leaving a server and
 * switching to singleplayer are two overloads of {@code Minecraft#disconnect}, so the cleanup hook is
 * anchored where the client actually tears the level down.</p>
 */
@Mixin(Minecraft.class)
public class MinecraftClientMixin {

    @Inject(method = "tick", at = @At("HEAD"))
    private void turtle$tick(CallbackInfo ci) {
        Optimizer.tick();
    }

    /** Left a server. */
    @Inject(method = "disconnect(Lnet/minecraft/client/gui/screens/Screen;ZZ)V", at = @At("HEAD"))
    private void turtle$disconnect(Screen screen, boolean keepResourcePacks, boolean stopSound,
                                   CallbackInfo ci) {
        Optimizer.onDisconnect();
    }

    /** Loaded a different world / went to singleplayer. */
    @Inject(method = "disconnect(Lnet/minecraft/client/gui/screens/Screen;Z)V", at = @At("HEAD"))
    private void turtle$disconnectToWorld(Screen screen, boolean stopSound, CallbackInfo ci) {
        Optimizer.onDisconnect();
    }
}
