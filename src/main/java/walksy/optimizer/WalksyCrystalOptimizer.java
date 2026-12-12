package walksy.optimizer;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientEntityEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import net.minecraft.util.hit.BlockHitResult;

public class WalksyCrystalOptimizer implements ClientModInitializer {
    private static Optimizer optimizer;

    @Override
    public void onInitializeClient() {
        optimizer = new Optimizer(OptimizerConfig.load());
        ClientTickEvents.START_CLIENT_TICK.register(optimizer::tick);
        ClientTickEvents.END_CLIENT_TICK.register(optimizer.anchors::endTick);
        ClientTickEvents.END_CLIENT_TICK.register(optimizer.totems::endTick);
        ClientTickEvents.END_CLIENT_TICK.register(optimizer.consumables::tick);
        WorldRenderEvents.BEFORE_BLOCK_OUTLINE.register((context, hit) ->
                !(hit instanceof BlockHitResult block) || !optimizer.anchors.hidden(context.world(),
                        block.getBlockPos(), context.world().getBlockState(block.getBlockPos())));
        ClientEntityEvents.ENTITY_LOAD.register(optimizer::onSpawn);
        ClientEntityEvents.ENTITY_UNLOAD.register(optimizer::onUnload);
        WorldRenderEvents.AFTER_ENTITIES.register(optimizer::render);
    }

    public static Optimizer getOptimizer() {
        return optimizer;
    }
}
