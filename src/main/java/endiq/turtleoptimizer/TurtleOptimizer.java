package endiq.turtleoptimizer;

import net.fabricmc.api.ClientModInitializer;

public class TurtleOptimizer implements ClientModInitializer {

    @Override
    public void onInitializeClient() {
        OptimizerConfig.load();
    }
}
