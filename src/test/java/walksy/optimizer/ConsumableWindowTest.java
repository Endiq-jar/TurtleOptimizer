package walksy.optimizer;

final class ConsumableWindowTest {
    static void run() {
        assert ConsumableWindow.fastForward(32, true, true) == 1;
        assert ConsumableWindow.fastForward(1, true, true) == 1;
        assert ConsumableWindow.fastForward(0, true, true) == 0;
        assert ConsumableWindow.fastForward(32, false, true) == 32;
        assert ConsumableWindow.fastForward(32, true, false) == 32;
        assert ConsumableWindow.fastForward(-1, true, true) == -1;
    }
}
