package endiq.turtleoptimizer.gui;

import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.layouts.HeaderAndFooterLayout;
import net.minecraft.client.gui.layouts.LinearLayout;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;

import endiq.turtleoptimizer.OptimizerConfig;
import endiq.turtleoptimizer.OptimizerFeature;

/**
 * The in-game settings screen, ported to 26.4's layout system.
 *
 * <p>26.4 no longer places widgets by coordinate. A screen builds a {@link HeaderAndFooterLayout} and
 * {@link LinearLayout}s and asks the layout to visit its widgets, which is what makes the screen
 * resize correctly without hand-managed positions. This port follows that pattern rather than
 * setting x/y directly, because hand-placed widgets would drift on a resize.</p>
 *
 * <p>Saves on every click, no OK/Cancel: every setting here is safe to change mid-fight, and a
 * dismissable dialog is just a way to lose a change you just made.</p>
 */
public class OptimizerScreen extends Screen {

    private static final Component TITLE = Component.literal("Turtle Optimizer");

    private final Screen parent;
    private HeaderAndFooterLayout layout;

    public OptimizerScreen(Screen parent) {
        super(TITLE);
        this.parent = parent;
    }

    @Override
    protected void init() {
        this.layout = new HeaderAndFooterLayout(this);
        this.layout.setHeaderHeight(24);

        this.addContents();
        this.addFooter();

        this.layout.visitWidgets(this::addRenderableWidget);
        this.layout.arrangeElements();
    }

    private void addContents() {
        LinearLayout body = LinearLayout.vertical().spacing(3);
        body.defaultCellSetting().alignHorizontallyCenter();

        // Level row first: it is the one knob that changes everything else.
        body.addChild(Button.builder(levelLabel(), button -> {
            int next = OptimizerConfig.level - 1;
            if (next < OptimizerConfig.OFF) {
                next = OptimizerConfig.EXTREME;
            }
            OptimizerConfig.setLevel(next);
            button.setMessage(levelLabel());
        }).width(200).build());

        for (OptimizerFeature feature : OptimizerFeature.values()) {
            body.addChild(Button.builder(featureLabel(feature), button -> {
                OptimizerConfig.setPreference(feature, !OptimizerConfig.preference(feature));
                OptimizerConfig.save();
                button.setMessage(featureLabel(feature));
            }).width(200).build());
        }

        this.layout.addToContents(body);
    }

    private void addFooter() {
        this.layout.addToFooter(Button.builder(CommonComponents.GUI_DONE, button -> this.onClose())
                .width(200).build());
    }

    @Override
    public void onClose() {
        OptimizerConfig.save();
        if (this.minecraft != null) {
            this.minecraft.setScreen(this.parent);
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
