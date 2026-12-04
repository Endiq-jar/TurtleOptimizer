package walksy.optimizer;

import net.fabricmc.api.ClientModInitializer;

public class WalksyCrystalOptimizer implements ClientModInitializer {

    @Override
    public void onInitializeClient() {
        OptimizerConfig.load();
    }
}
