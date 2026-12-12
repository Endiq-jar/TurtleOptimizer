package walksy.optimizer;

final class TotemWindowTest {
    static void run() {
        var window = new TotemWindow();
        Object main = new Object();
        Object off = new Object();
        assert !window.observe(null, null) && !window.refreshDue();
        assert window.observe(main, null);
        assert !window.observe(main, null);
        assert window.refreshDue() && window.refreshDue() && !window.refreshDue();
        assert window.observe(null, main); // swap into offhand
        assert window.observe(null, off); // same item, corrected stack identity
        assert window.observe(null, null); // consumed or rejected swap
        assert window.refreshDue() && window.refreshDue() && !window.refreshDue();

        window.activate(3, 19, 0);
        assert window.previewHealth(19) && window.previewAbsorption(0);
        assert window.refreshDue();
        window.healthConfirmed();
        assert !window.previewHealth(19) && window.previewAbsorption(0);
        assert !window.previewAbsorption(6) && !window.previewAbsorption(0);
        window.activate(2, 4, 6);
        window.absorptionConfirmed();
        assert !window.previewAbsorption(6) && window.previewHealth(4);
        assert !window.tick() && window.tick();
        assert !window.previewHealth(4) && !window.previewAbsorption(6) && !window.tick();
        window.activate(2, 10, 0);
        assert !window.tick();
        window.activate(3, 1, 8); // a second pop starts its own correction window
        assert !window.previewHealth(2) && !window.previewHealth(1);
        assert !window.tick() && !window.tick() && window.tick();
    }
}
