package com.kitastudio.ui;

import com.jme3.input.MouseInput;
import com.jme3.math.FastMath;
import com.jme3.math.Vector3f;
import com.jme3.scene.Spatial;
import com.jme3.scene.Spatial.CullHint;
import com.simsilica.lemur.Axis;
import com.simsilica.lemur.Button;
import com.simsilica.lemur.Container;
import com.simsilica.lemur.DefaultRangedValueModel;
import com.simsilica.lemur.FillMode;
import com.simsilica.lemur.HAlignment;
import com.simsilica.lemur.Label;
import com.simsilica.lemur.Panel;
import com.simsilica.lemur.ProgressBar;
import com.simsilica.lemur.RangedValueModel;
import com.simsilica.lemur.component.SpringGridLayout;
import com.simsilica.lemur.core.VersionedReference;
import com.simsilica.lemur.event.CursorButtonEvent;
import com.simsilica.lemur.event.CursorEventControl;
import com.simsilica.lemur.event.CursorMotionEvent;
import com.simsilica.lemur.event.DefaultCursorListener;
import java.util.Locale;
import java.util.function.DoubleFunction;

/** A big slider: click or drag the bar, double-click to reset, - and + to step. The wheel scrolls the page instead. */
final class Scrubber {

    // Two clicks closer together than this count as a double-click.
    private static final long DOUBLE_CLICK_MILLIS = 350;
    private static final float BAR_HEIGHT = 22f;
    // The purple fill has rounded ends 8 px wide each (StudioStyle); narrower than both, they would spill out.
    private static final float MIN_FILL_WIDTH = 16f;

    private final RangedValueModel model;
    private final double step;
    private final double defaultValue;
    private final String format;
    // Shows the value its own way instead of with the format; null to use the format.
    private DoubleFunction<String> label;
    private final Label value;
    private final ProgressBar bar;
    // Lemur models do not call us back; changed() asks each frame whether the value moved.
    private final VersionedReference<Double> changes;

    private boolean dragging;
    private long lastClick;

    /**
     * @param format how to show the value, for example "%+.1f st"
     * @param step   the smallest change; values snap to it
     */
    Scrubber(Container parent, String name, String format,
             double min, double max, double defaultValue, double step) {
        this.format = format;
        this.step = step;
        this.defaultValue = defaultValue;
        this.model = new DefaultRangedValueModel(min, max, defaultValue);

        Container box = parent.addChild(new Container(StudioStyle.SCRUBBER));
        Container top = box.addChild(new Container(new SpringGridLayout(Axis.X, Axis.Y, FillMode.First, FillMode.Even)));
        top.addChild(new Label(name, StudioStyle.SCRUBBER_NAME));
        value = top.addChild(new Label("", StudioStyle.SCRUBBER_VALUE));
        value.setTextHAlignment(HAlignment.Right);

        Container line = box.addChild(new Container(new SpringGridLayout(Axis.X, Axis.Y, FillMode.First, FillMode.Even)));
        bar = line.addChild(new ProgressBar(model, StudioStyle.NAME) {
            @Override
            public void updateLogicalState(float tpf) {
                super.updateLogicalState(tpf);
                // Near the minimum the fill is too thin for its rounded ends, so it is left out instead.
                Panel fill = getValueIndicator();
                fill.setCullHint(fill.getSize().x < MIN_FILL_WIDTH ? CullHint.Always : CullHint.Inherit);
            }
        });
        bar.setPreferredSize(new Vector3f(20, BAR_HEIGHT, 0));
        CursorEventControl.addListenersToSpatial(bar, new BarListener());
        Button less = line.addChild(Widgets.iconButton(Icon.MINUS));
        less.addClickCommands(source -> nudge(-1));
        Button more = line.addChild(Widgets.iconButton(Icon.PLUS));
        more.addClickCommands(source -> nudge(1));

        changes = model.createReference();
        showText(defaultValue);
    }

    /** True once after the user changes the value. */
    boolean changed() {
        boolean moved = changes.update();
        if (moved) {
            showText(model.getValue());
        }
        return moved;
    }

    float value() {
        return (float) model.getValue();
    }

    /** Shows a value set elsewhere without reporting it as a change; cheap enough to call every frame. */
    void show(double newValue) {
        if (Math.abs(model.getValue() - newValue) > 1e-4) {
            model.setValue(newValue);
            showText(newValue);
        }
        changes.update();
    }

    /** Shows the value as {@code label} gives it, for values that are not plain numbers (such as f-numbers). */
    void setLabel(DoubleFunction<String> label) {
        this.label = label;
        showText(model.getValue());
    }

    private void nudge(int steps) {
        set(model.getValue() + steps * step);
    }

    // Values snap to whole steps, so dragging gives tidy numbers.
    private void set(double newValue) {
        double snapped = Math.round(newValue / step) * step;
        model.setValue(Math.max(model.getMinimum(), Math.min(model.getMaximum(), snapped)));
    }

    // Turns a screen position into a value: the bar's left edge is the minimum, its right edge the maximum.
    private void setFromScreen(float screenX) {
        float left = bar.getWorldTranslation().x;
        float width = bar.getSize().x;
        if (width <= 0) {
            return;
        }
        float share = FastMath.clamp((screenX - left) / width, 0f, 1f);
        set(model.getMinimum() + share * (model.getMaximum() - model.getMinimum()));
    }

    private void showText(double newValue) {
        value.setText(label != null ? label.apply(newValue) : String.format(Locale.ROOT, format, newValue));
    }

    // Lemur keeps sending moves while the button is held, even off the bar, so dragging past the ends works.
    private final class BarListener extends DefaultCursorListener {

        @Override
        public void cursorButtonEvent(CursorButtonEvent event, Spatial target, Spatial capture) {
            if (event.getButtonIndex() != MouseInput.BUTTON_LEFT) {
                return;
            }
            event.setConsumed();
            if (!event.isPressed()) {
                dragging = false;
                return;
            }
            long now = System.currentTimeMillis();
            if (now - lastClick < DOUBLE_CLICK_MILLIS) {
                set(defaultValue);
                lastClick = 0;
                return;
            }
            lastClick = now;
            dragging = true;
            setFromScreen(event.getX());
        }

        @Override
        public void cursorMoved(CursorMotionEvent event, Spatial target, Spatial capture) {
            if (dragging) {
                setFromScreen(event.getX());
                event.setConsumed();
            }
        }
    }
}
