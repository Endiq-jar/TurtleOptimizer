package walksy.optimizer;

import java.util.ArrayList;
import java.util.List;

/** Standalone Java 17 regression checks; run with assertions enabled (-ea). */
public final class PredictionsTest {
    private record Crystal(int id) {}

    public static void main(String[] args) {
        AnchorPredictionsTest.run();
        TotemWindowTest.run();
        ExplosionRebuildsTest.run();
        ConsumableWindowTest.run();
        var predictions = new Predictions<String, Crystal>(3);
        var preview = new Crystal(1);
        var real = new Crystal(2);
        predictions.place("base", preview);
        predictions.place("base", real);
        predictions.place("other", null);
        var rendered = new ArrayList<Crystal>();
        predictions.forEachVisual(rendered::add);
        assert rendered.equals(List.of(preview));
        assert predictions.confirm(new String("base")) == preview;
        assert !predictions.pending("base") && predictions.pending("other");

        assert predictions.hide(real);
        assert !predictions.hide(real);
        assert !predictions.hidden(new Crystal(real.id()));
        predictions.place("base", preview);
        predictions.unload(real);
        assert !predictions.hidden(real) && predictions.pending("base");

        predictions.expectSound("base");
        predictions.expectSound("base");
        assert !predictions.consumeSound("other");
        assert predictions.consumeSound("base") && predictions.expectsSound("base");
        assert predictions.consumeSound("base") && !predictions.expectsSound("base");

        predictions.hide(real);
        predictions.expectSound("base");
        predictions.tick();
        predictions.tick();
        assert predictions.hidden(real) && predictions.pending("base");
        predictions.place("base", real); // Holding use must not extend a rejected prediction.
        predictions.tick();
        assert !predictions.pending("base") && !predictions.pending("other");
        assert !predictions.hidden(real) && !predictions.consumeSound("base");

        predictions.hide(real);
        predictions.place("base", preview);
        predictions.expectSound("base");
        predictions.clear();
        assert !predictions.hidden(real) && !predictions.pending("base") && !predictions.expectsSound("base");
    }
}
