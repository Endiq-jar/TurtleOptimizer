package endiq.turtleoptimizer.gui;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.text.Text;

import endiq.turtleoptimizer.OptimizerConfig;
import endiq.turtleoptimizer.OptimizerFeature;

/**
 * The in-game settings screen for 1.21.1.
 *
 * <p>1.21.1 names differ from 1.19.2 in ways a compiler catches and nothing else does:
 * {@code onClose} became {@link #removed()}, {@code isPauseScreen} became {@link #shouldPause()}, and the
 * render parameter is {@code DrawContext}. The font field is {@code textRenderer}, not {@code font} - it
 * was renamed in 1.19 and renamed back later, which is exactly the kind of churn a mapping table hides.</p>
 *
 * <p>Saves on every click, no OK/Cancel. Every setting here is safe to change mid-fight.</p>
 */
public class OptimizerScreen extends Screen {

    private static final Text TITLE = Text.literal("Turtle Optimizer");
    private static final int ROW_HEIGHT = 20;
    private static final int BUTTON_WIDTH = 150;
    private static final int GAP = 4;

    private final Screen parent;

    public OptimizerScreen(Screen parent) {
        super(TITLE);
        this.parent = parent;
    }

    @Override
    protected void init() {
        int centerX = this.width / 2;
        int top = 36;

        this.addDrawableChild(ButtonWidget.builder(levelLabel(), button -> {
            int next = OptimizerConfig.level - 1;
            if (next < OptimizerConfig.OFF) {
                next = OptimizerConfig.EXTREME;
            }
            OptimizerConfig.setLevel(next);
            button.setMessage(levelLabel());
        }).dimensions(centerX - BUTTON_WIDTH / 2, top, BUTTON_WIDTH, ROW_HEIGHT).build());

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

            this.addDrawableChild(ButtonWidget.builder(featureLabel(feature), button -> {
                OptimizerConfig.setPreference(feature, !OptimizerConfig.preference(feature));
                OptimizerConfig.save();
                button.setMessage(featureLabel(feature));
            }).dimensions(x, y, BUTTON_WIDTH, ROW_HEIGHT).build());
        }

        this.addDrawableChild(ButtonWidget.builder(Text.literal("Done"), button -> this.removed())
                .dimensions(centerX - BUTTON_WIDTH / 2, this.height - 28, BUTTON_WIDTH, ROW_HEIGHT).build());
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        this.renderBackground(context, mouseX, mouseY, delta);
        context.drawCenteredTextWithShadow(this.textRenderer, this.title, this.width / 2, 12, 0xFFFFFF);
        super.render(context, mouseX, mouseY, delta);
    }

    @Override
    public void removed() {
        OptimizerConfig.save();
        if (this.client != null) {
            this.client.setScreen(this.parent);
        }
    }

    private static Text levelLabel() {
        return Text.literal("Level: " + OptimizerConfig.levelName() + " (" + OptimizerConfig.level + ")");
    }

    private static Text featureLabel(OptimizerFeature feature) {
        return Text.literal((OptimizerConfig.preference(feature) ? "[x] " : "[ ] ") + prettyName(feature));
    }

    private static String prettyName(OptimizerFeature feature) {
        String raw = feature.name().toLowerCase(java.util.Locale.ROOT).replace('_', ' ');
        return Character.toUpperCase(raw.charAt(0)) + raw.substring(1);
    }

    @Override
    public boolean shouldPause() {
        return false;
    }
}
