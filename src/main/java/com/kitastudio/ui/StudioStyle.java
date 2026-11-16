package com.kitastudio.ui;

import com.jme3.math.ColorRGBA;
import com.simsilica.lemur.GuiGlobals;
import com.simsilica.lemur.Insets3f;
import com.simsilica.lemur.component.QuadBackgroundComponent;
import com.simsilica.lemur.style.Attributes;
import com.simsilica.lemur.style.ElementId;
import com.simsilica.lemur.style.Styles;

/**
 * The studio's look: a dark panel with warm accents, written in Java so no extra library is needed.
 * Lemur looks up these settings by element name whenever a label, button or slider is created,
 * so {@link #apply()} must run before the panel is built.
 */
final class StudioStyle {

    static final String NAME = "kita";
    /** Element name for section headings such as "LIGHTS". */
    static final ElementId HEADER = new ElementId("header");
    /** Element name for the small grey hint text. */
    static final ElementId HINT = new ElementId("hint");

    static final ColorRGBA PANEL = new ColorRGBA(0.07f, 0.07f, 0.08f, 0.88f);
    private static final ColorRGBA TEXT = new ColorRGBA(0.92f, 0.92f, 0.92f, 1f);
    private static final ColorRGBA MUTED = new ColorRGBA(0.6f, 0.6f, 0.62f, 1f);
    private static final ColorRGBA ACCENT = new ColorRGBA(1f, 0.72f, 0.35f, 1f);
    private static final ColorRGBA BUTTON = new ColorRGBA(0.2f, 0.2f, 0.23f, 1f);
    private static final ColorRGBA TRACK = new ColorRGBA(0.14f, 0.14f, 0.16f, 1f);

    private StudioStyle() {
    }

    static void apply() {
        Styles styles = GuiGlobals.getInstance().getStyles();

        // Settings for every element in this style.
        Attributes all = styles.getSelector(NAME);
        all.set("fontSize", 15f);
        all.set("color", TEXT);

        styles.getSelector("label", NAME).set("insets", new Insets3f(2, 4, 2, 4));

        Attributes header = styles.getSelector(HEADER.getId(), NAME);
        header.set("color", ACCENT);
        header.set("fontSize", 13f);
        header.set("insets", new Insets3f(10, 4, 2, 4));

        Attributes hint = styles.getSelector(HINT.getId(), NAME);
        hint.set("color", MUTED);
        hint.set("fontSize", 12f);

        // Buttons: grey blocks with breathing room; the text lights up in the accent colour on hover.
        Attributes button = styles.getSelector("button", NAME);
        button.set("background", new QuadBackgroundComponent(BUTTON));
        button.set("insets", new Insets3f(2, 2, 2, 2));
        button.set("highlightColor", ACCENT);
        button.set("focusColor", ACCENT);

        // Sliders: a dark track with an accent-coloured handle and small step buttons at each end.
        styles.getSelector("slider.range", NAME).set("background", new QuadBackgroundComponent(TRACK));
        Attributes thumb = styles.getSelector("slider.thumb.button", NAME);
        thumb.set("background", new QuadBackgroundComponent(ACCENT));
        thumb.set("text", "  ");
        thumb.set("insets", new Insets3f(0, 0, 0, 0));
        Attributes steps = styles.getSelector("slider.left.button", NAME);
        steps.set("background", new QuadBackgroundComponent(BUTTON));
        steps.set("text", " - ");
        Attributes stepsRight = styles.getSelector("slider.right.button", NAME);
        stepsRight.set("background", new QuadBackgroundComponent(BUTTON));
        stepsRight.set("text", " + ");

        styles.setDefaultStyle(NAME);
    }
}
