package com.kitastudio.ui;

import com.jme3.asset.AssetManager;
import com.jme3.font.BitmapFont;
import com.jme3.math.ColorRGBA;
import com.jme3.math.Vector3f;
import com.simsilica.lemur.GuiGlobals;
import com.simsilica.lemur.Insets3f;
import com.simsilica.lemur.component.QuadBackgroundComponent;
import com.simsilica.lemur.style.Attributes;
import com.simsilica.lemur.style.ElementId;
import com.simsilica.lemur.style.Styles;

/**
 * The studio's look, modelled on clean web dashboards such as krepling.com: a light grey sidebar,
 * white rounded cards, black text in the Inter typeface, grey tabs with the active one in white,
 * a black pill for the main action, and purple for anything selected.
 *
 * Lemur looks these settings up by element name when a label, button or slider is created,
 * so {@link #apply} must run before the sidebar is built. Lemur matches names from the end:
 * "primary.button" gets everything "button" has, then its own changes on top.
 */
final class StudioStyle {

    static final String NAME = "kita";

    static final ElementId SIDEBAR = new ElementId("sidebar.container");
    static final ElementId CARD = new ElementId("card.container");
    static final ElementId TAB_BAR = new ElementId("tabbar.container");
    static final ElementId TITLE = new ElementId("title.label");
    static final ElementId CARD_TITLE = new ElementId("cardtitle.label");
    static final ElementId HINT = new ElementId("hint.label");
    static final ElementId PRIMARY = new ElementId("primary.button");
    static final ElementId CHOICE = new ElementId("choice.button");
    static final ElementId CHOSEN = new ElementId("chosen.choice.button");
    static final ElementId TAB = new ElementId("tab.button");
    static final ElementId ACTIVE_TAB = new ElementId("active.tab.button");
    static final ElementId QUIET = new ElementId("quiet.button");
    /** The vertical slider used as a scroll bar; Lemur names its parts "scroll.slider.range" and so on. */
    static final ElementId SCROLL_BAR = new ElementId("scroll.slider");

    private static final ColorRGBA CANVAS = rgb(0xF2F2F2);
    private static final ColorRGBA CARD_COLOR = rgb(0xFFFFFF);
    private static final ColorRGBA INK = rgb(0x141414);
    private static final ColorRGBA MUTED = rgb(0x7A7A7A);
    private static final ColorRGBA SOFT = rgb(0xEEEEEE);
    private static final ColorRGBA TAB_TRACK = rgb(0xE4E4E4);
    private static final ColorRGBA ACCENT = rgb(0xB154F9);
    private static final ColorRGBA ACCENT_TINT = rgb(0xF4E9FE);
    private static final ColorRGBA CLEAR = new ColorRGBA(0, 0, 0, 0);

    private StudioStyle() {
    }

    static void apply(AssetManager assetManager) {
        BitmapFont body = FontFactory.create(assetManager, "/Fonts/Inter-Regular.ttf", 13);
        BitmapFont small = FontFactory.create(assetManager, "/Fonts/Inter-Regular.ttf", 12);
        BitmapFont medium = FontFactory.create(assetManager, "/Fonts/Inter-Medium.ttf", 13);
        BitmapFont heading = FontFactory.create(assetManager, "/Fonts/Inter-Medium.ttf", 15);
        BitmapFont title = FontFactory.create(assetManager, "/Fonts/Inter-Medium.ttf", 20);

        Styles styles = GuiGlobals.getInstance().getStyles();

        // Defaults for every element.
        Attributes all = styles.getSelector(NAME);
        all.set("font", body);
        all.set("fontSize", 13f);
        all.set("color", INK);
        // Lemur's default style puts a dark shadow behind text; flat design has none.
        all.set("shadowColor", CLEAR);
        all.set("highlightShadowColor", CLEAR);
        all.set("focusShadowColor", CLEAR);
        all.set("textVAlignment", com.simsilica.lemur.VAlignment.Center);

        styleText(styles, title, heading, small);
        styleContainers(styles);
        styleButtons(styles, medium);
        styleSlider(styles);

        styles.setDefaultStyle(NAME);
    }

    private static void styleText(Styles styles, BitmapFont title, BitmapFont heading, BitmapFont small) {
        styles.getSelector("label", NAME).set("insets", new Insets3f(2, 0, 2, 0));

        Attributes titleText = styles.getSelector(TITLE.getId(), NAME);
        titleText.set("font", title);
        titleText.set("fontSize", 20f);

        Attributes cardTitle = styles.getSelector(CARD_TITLE.getId(), NAME);
        cardTitle.set("font", heading);
        cardTitle.set("fontSize", 15f);
        cardTitle.set("insets", new Insets3f(0, 0, 8, 0));

        Attributes hint = styles.getSelector(HINT.getId(), NAME);
        hint.set("font", small);
        hint.set("fontSize", 12f);
        hint.set("color", MUTED);
    }

    private static void styleContainers(Styles styles) {
        Attributes sidebar = styles.getSelector(SIDEBAR.getId(), NAME);
        sidebar.set("background", new QuadBackgroundComponent(CANVAS, 12, 14));

        // White cards with soft corners; the bottom inset is the gap to the next card.
        Attributes card = styles.getSelector(CARD.getId(), NAME);
        card.set("background", RoundedShapes.filled(CARD_COLOR, 14, 14, 12));
        card.set("insets", new Insets3f(0, 0, 10, 0));

        Attributes tabBar = styles.getSelector(TAB_BAR.getId(), NAME);
        tabBar.set("background", RoundedShapes.filled(TAB_TRACK, 12, 4, 4));
        tabBar.set("insets", new Insets3f(10, 0, 12, 0));
    }

    private static void styleButtons(Styles styles, BitmapFont medium) {
        // Ordinary buttons: light grey, rounded, purple text on hover.
        Attributes button = styles.getSelector("button", NAME);
        button.set("font", medium);
        button.set("background", RoundedShapes.filled(SOFT, 10, 12, 7));
        button.set("insets", new Insets3f(2, 2, 2, 2));
        button.set("highlightColor", ACCENT);
        button.set("focusColor", INK);

        // The main action: a black pill with white text, like the "Checkout" button on krepling.com.
        Attributes primary = styles.getSelector(PRIMARY.getId(), NAME);
        primary.set("background", RoundedShapes.filled(INK, 16, 16, 9));
        primary.set("color", ColorRGBA.White);
        primary.set("highlightColor", rgb(0xD9B3FC));
        primary.set("focusColor", ColorRGBA.White);

        // Options to pick from (models, lights): grey until chosen, then purple.
        styles.getSelector(CHOICE.getId(), NAME).set("background", RoundedShapes.filled(SOFT, 10, 12, 8));
        Attributes chosen = styles.getSelector(CHOSEN.getId(), NAME);
        chosen.set("background", RoundedShapes.filled(ACCENT_TINT, 10, 12, 8));
        chosen.set("color", ACCENT);
        chosen.set("focusColor", ACCENT);

        // Small text-only buttons such as "Remove".
        Attributes quiet = styles.getSelector(QUIET.getId(), NAME);
        quiet.set("background", RoundedShapes.filled(CLEAR, 8, 8, 7));
        quiet.set("color", MUTED);
        quiet.set("focusColor", MUTED);

        // Tabs: plain text on the grey track; the open tab is a white chip.
        Attributes tab = styles.getSelector(TAB.getId(), NAME);
        tab.set("background", RoundedShapes.filled(CLEAR, 9, 10, 7));
        tab.set("color", MUTED);
        tab.set("focusColor", MUTED);
        tab.set("textHAlignment", com.simsilica.lemur.HAlignment.Center);
        Attributes activeTab = styles.getSelector(ACTIVE_TAB.getId(), NAME);
        activeTab.set("background", RoundedShapes.filled(CARD_COLOR, 9, 10, 7));
        activeTab.set("color", INK);
        activeTab.set("focusColor", INK);
    }

    private static void styleSlider(Styles styles) {
        // A thin grey track: the insets squeeze the track's background into a narrow line.
        Attributes range = styles.getSelector("slider.range", NAME);
        range.set("background", RoundedShapes.filled(TAB_TRACK, 2, 0, 0));
        range.set("insets", new Insets3f(8, 0, 8, 0));

        // A round purple handle.
        Attributes thumb = styles.getSelector("slider.thumb.button", NAME);
        thumb.set("background", RoundedShapes.filled(ACCENT, 7, 0, 0));
        thumb.set("text", "");
        thumb.set("insets", new Insets3f(0, 0, 0, 0));
        thumb.set("preferredSize", new Vector3f(14, 14, 0));

        // Small grey step buttons at each end.
        for (String end : new String[] {"slider.left.button", "slider.right.button"}) {
            Attributes step = styles.getSelector(end, NAME);
            step.set("background", RoundedShapes.filled(CLEAR, 4, 4, 2));
            step.set("color", MUTED);
            step.set("insets", new Insets3f(0, 0, 0, 0));
        }
        styles.getSelector("slider.left.button", NAME).set("text", "\u2212");
        styles.getSelector("slider.right.button", NAME).set("text", "+");

        // The scroll bar: the same thin track and handle, standing upright, without step buttons.
        Attributes scrollRange = styles.getSelector(SCROLL_BAR.getId() + ".range", NAME);
        scrollRange.set("insets", new Insets3f(2, 6, 2, 6));
        for (String end : new String[] {"up.button", "down.button"}) {
            Attributes step = styles.getSelector(SCROLL_BAR.getId() + "." + end, NAME);
            step.set("background", RoundedShapes.filled(CLEAR, 2, 0, 0));
            step.set("text", "");
            step.set("insets", new Insets3f(0, 0, 0, 0));
            step.set("preferredSize", new Vector3f(14, 2, 0));
        }
    }

    // Colours written as hex, the way design tools and websites show them. Those are screen (sRGB) colours,
    // while the engine blends in linear values and converts back for the screen, so convert them first;
    // otherwise black text would come out grey.
    private static ColorRGBA rgb(int hex) {
        return new ColorRGBA().setAsSrgb(
                ((hex >> 16) & 0xFF) / 255f, ((hex >> 8) & 0xFF) / 255f, (hex & 0xFF) / 255f, 1f);
    }
}
