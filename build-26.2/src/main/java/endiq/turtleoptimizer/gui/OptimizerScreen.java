package endiq.turtleoptimizer.gui;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;

import endiq.turtleoptimizer.OptimizerConfig;
import endiq.turtleoptimizer.OptimizerFeature;

/**
 * The in-game settings screen.
 *
 * <p>Uses the {@code GuiGraphics} render API and coordinate-placed buttons, which is what 1.21.1 and
 * 26.2 both accept. It deliberately avoids the newer layout system: the layout classes differ between
 * the two targets, while plain widget coordinates plus {@code init()} work on both.</p>
 *
 * <p>Saves on every click, no OK/Cancel. Every setting here is safe to change mid-fight, and a
 * dismissable dialog is just a way to lose a change you just made.</p>
 */
public class OptimizerScreen extends Screen {

    private static final Component TITLE = Component.literal("Turtle Optimizer");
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

        this.addRenderableWidget(Button.builder(levelLabel(), button -> {
            int next = OptimizerConfig.level - 1;
            if (next < OptimizerConfig.OFF) {
                next = OptimizerConfig.EXTREME;
            }
            OptimizerConfig.setLevel(next);
            button.setMessage(levelLabel());
        }).pos(centerX - BUTTON_WIDTH / 2, top).size(BUTTON_WIDTH, ROW_HEIGHT).build());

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

            this.addRenderableWidget(Button.builder(featureLabel(feature), button -> {
                OptimizerConfig.setPreference(feature, !OptimizerConfig.preference(feature));
                OptimizerConfig.save();
                button.setMessage(featureLabel(feature));
            }).pos(x, y).size(BUTTON_WIDTH, ROW_HEIGHT).build());
        }

        this.addRenderableWidget(Button.builder(CommonComponents.GUI_DONE, button -> this.onClose())
                .pos(centerX - BUTTON_WIDTH / 2, this.height - 28).size(BUTTON_WIDTH, ROW_HEIGHT).build());
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta) {
        this.extractBackground(graphics, mouseX, mouseY, delta);
        int titleWidth = this.font.width(this.title);
        graphics.text(this.font, this.title, (this.width - titleWidth) / 2, 12, 0xFFFFFF);
        super.extractRenderState(graphics, mouseX, mouseY, delta);
    }

    @Override
    public void onClose() {
        OptimizerConfig.save();
        // 26.2 has no Screen.minecraft field; screen management lives on Gui.
        net.minecraft.client.Minecraft client = net.minecraft.client.Minecraft.getInstance();
        if (client != null) {
            client.gui.setScreen(this.parent);
        }
    }

    /** "Level: extreme (3)" - the number matters because it is what the config file stores. */
    private static Component levelLabel() {
        return Component.literal("Level: " + OptimizerConfig.levelName() + " (" + OptimizerConfig.level + ")");
    }

    /**
     * A feature's row label. Shows the stored preference, not the effective value, so setting the whole
     * mod to level 0 does not make every row claim it is off.
     */
    private static Component featureLabel(OptimizerFeature feature) {
        return Component.literal((OptimizerConfig.preference(feature) ? "[x] " : "[ ] ") + prettyName(feature));
    }

    private static String prettyName(OptimizerFeature feature) {
        String raw = feature.name().toLowerCase(java.util.Locale.ROOT).replace('_', ' ');
        return Character.toUpperCase(raw.charAt(0)) + raw.substring(1);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
