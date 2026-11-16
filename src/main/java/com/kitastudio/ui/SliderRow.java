package com.kitastudio.ui;

import com.jme3.math.Vector3f;
import com.simsilica.lemur.Container;
import com.simsilica.lemur.DefaultRangedValueModel;
import com.simsilica.lemur.HAlignment;
import com.simsilica.lemur.Label;
import com.simsilica.lemur.Panel;
import com.simsilica.lemur.Slider;
import com.simsilica.lemur.core.VersionedReference;
import java.util.Locale;

/**
 * One row of the panel: a name, a slider and the current value, for example "Power [----|--] +1.0 st".
 * Every row uses the same column widths so the sliders line up.
 */
final class SliderRow {

    // Together these fill a sidebar card: 360 px sidebar, minus its edges and the card's padding.
    private static final float NAME_WIDTH = 82f;
    private static final float SLIDER_WIDTH = 160f;
    private static final float VALUE_WIDTH = 62f;

    private final Slider slider;
    private final Label value;
    private final String format;
    // Lemur sliders do not call us back; instead we ask each frame whether the value changed.
    private final VersionedReference<Double> changes;

    /**
     * @param format how to show the value, for example "%+.1f st"
     * @param step   how much the - and + buttons change the value
     */
    SliderRow(Container parent, String name, String format,
              double min, double max, double start, double step) {
        this.format = format;
        Container row = parent.addChild(new Container());
        setWidth(row.addChild(new Label(name), 0, 0), NAME_WIDTH);
        slider = row.addChild(new Slider(new DefaultRangedValueModel(min, max, start)), 0, 1);
        slider.setDelta(step);
        setWidth(slider, SLIDER_WIDTH);
        value = row.addChild(new Label(""), 0, 2);
        value.setTextHAlignment(HAlignment.Right);
        setWidth(value, VALUE_WIDTH);
        changes = slider.getModel().createReference();
        showText(start);
    }

    /** True once after the user moves the slider. */
    boolean changed() {
        boolean moved = changes.update();
        if (moved) {
            showText(slider.getModel().getValue());
        }
        return moved;
    }

    float value() {
        return (float) slider.getModel().getValue();
    }

    /**
     * Moves the slider to a value set elsewhere (another light selected, or the keyboard moved the light)
     * without reporting it back as a change by the user. Does nothing if the value is already shown,
     * so it is cheap to call every frame.
     */
    void show(double newValue) {
        if (Math.abs(slider.getModel().getValue() - newValue) > 1e-4) {
            slider.getModel().setValue(newValue);
            showText(newValue);
        }
        changes.update();
    }

    private void showText(double newValue) {
        value.setText(String.format(Locale.ROOT, format, newValue));
    }

    // Lemur sizes elements to fit their content; fixing the width keeps the columns aligned.
    private static void setWidth(Panel element, float width) {
        Vector3f size = element.getPreferredSize();
        element.setPreferredSize(new Vector3f(width, size.y, size.z));
    }
}
