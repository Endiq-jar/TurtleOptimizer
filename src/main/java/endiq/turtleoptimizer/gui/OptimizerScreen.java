package endiq.turtleoptimizer.gui;

import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.text.Text;

import endiq.turtleoptimizer.OptimizerConfig;
import endiq.turtleoptimizer.OptimizerFeature;

/**
 * The in-game settings screen, so nobody has to hand edit a properties file.
 *
 * <p>Two things are on it: one line that cycles the aggression level, and one toggle per optimizer.
 * Everything saves the moment it is clicked - there is no OK/Cancel, because in this mod every setting
 * is safe to apply mid-fight and a screen that can be dismissed without saving is a way to lose a
 * setting you just changed.</p>
 *
 * <p>Deliberately not built as a scroll list. With fourteen optimizers and five level rows this all fits
 * on a 720p screen in two columns, and a scrolling list would add a lot of machinery for no gain.</p>
 */
public class OptimizerScreen extends Screen {

    private static final int ROW_HEIGHT = 20;
    private static final int BUTTON_WIDTH = 150;
    private static final int GAP = 4;

    private static final String TITLE = "Turtle Optimizer";

    private final Screen parent;

    public OptimizerScreen(Screen parent) {
        super(Text.literal(TITLE));
        this.parent = parent;
    }

    @Override
    protected void init() {
        int centerX = this.width / 2;
        int top = 36;

        // Level row, full width, at the top where it is the first thing you see.
        this.addDrawableChild(new ButtonWidget(
                centerX - BUTTON_WIDTH / 2, top, BUTTON_WIDTH, ROW_HEIGHT,
                levelLabel(),
                button -> {
                    // Cycle 3 -> 2 -> 1 -> 0 -> 3 so the common case (going softer) is one click.
                    int next = OptimizerConfig.level - 1;
                    if (next < OptimizerConfig.OFF) {
                        next = OptimizerConfig.EXTREME;
                    }
                    OptimizerConfig.setLevel(next);
                    button.setMessage(levelLabel());
                }));

        // Two columns of features.
        int featuresTop = top + ROW_HEIGHT + GAP * 3;
        int leftX = centerX - BUTTON_WIDTH - GAP / 2;
        int rightX = centerX + GAP / 2;

        OptimizerFeature[] features = OptimizerFeature.values();
        int half = (features.length + 1) / 2;
        for (int i = 0; i < features.length; i++) {
            OptimizerFeature feature = features[i];
            boolean rightColumn = i >= half;
            int x = rightColumn ? rightX : leftX;
            int y = featuresTop + (rightColumn ? i - half : i) * (ROW_HEIGHT + 2);

            this.addDrawableChild(new ButtonWidget(
                    x, y, BUTTON_WIDTH, ROW_HEIGHT,
                    featureLabel(feature),
                    button -> {
                        OptimizerConfig.setPreference(feature, !OptimizerConfig.preference(feature));
                        OptimizerConfig.save();
                        button.setMessage(featureLabel(feature));
                    }));
        }

        this.addDrawableChild(new ButtonWidget(
                centerX - BUTTON_WIDTH / 2, this.height - 28, BUTTON_WIDTH, ROW_HEIGHT,
                Text.literal("Done"),
                button -> this.close()));
    }

    /** "Level: extreme (3)" - the number matters because it is what the config file stores. */
    private static Text levelLabel() {
        return Text.literal("Level: " + OptimizerConfig.levelName() + " (" + OptimizerConfig.level + ")");
    }

    /**
     * A feature's row label.
     *
     * <p>Shows the stored preference, not the effective value, so switching the whole mod to level 0 does
     * not make every row claim it is off - the choices are still there for when the level comes back.</p>
     */
    private static Text featureLabel(OptimizerFeature feature) {
        return Text.literal((OptimizerConfig.preference(feature) ? "[x] " : "[ ] ") + prettyName(feature));
    }

    /** {@code XP_BOTTLE} -> {@code XP bottle}. */
    private static String prettyName(OptimizerFeature feature) {
        String raw = feature.name().toLowerCase(java.util.Locale.ROOT).replace('_', ' ');
        return Character.toUpperCase(raw.charAt(0)) + raw.substring(1);
    }

    @Override
    public void render(MatrixStack matrices, int mouseX, int mouseY, float delta) {
        this.renderBackground(matrices);
        // Title, then the hint that explains what the screen does not show.
        this.textRenderer.drawWithShadow(matrices, TITLE, 8, 8, 0xFFFFFF);
        super.render(matrices, mouseX, mouseY, delta);
    }

    @Override
    public void close() {
        // Save once on the way out too; the level row already saves on click.
        OptimizerConfig.save();
        if (this.client != null) {
            this.client.setScreen(this.parent);
        }
    }

    @Override
    public boolean shouldPause() {
        // Safe to run while a world is loaded - these settings are all client side.
        return false;
    }
}
