package com.kitastudio.ui;

import com.jme3.asset.AssetManager;
import com.jme3.font.BitmapFont;
import com.jme3.math.ColorRGBA;
import com.jme3.math.Vector3f;
import com.simsilica.lemur.GuiGlobals;
import com.simsilica.lemur.HAlignment;
import com.simsilica.lemur.Insets3f;
import com.simsilica.lemur.VAlignment;
import com.simsilica.lemur.component.QuadBackgroundComponent;
import com.simsilica.lemur.style.Attributes;
import com.simsilica.lemur.style.ElementId;
import com.simsilica.lemur.style.Styles;

/** Lemur styles for the studio, matched by element name; {@link #apply} must run before the interface is built. */
final class StudioStyle {

    static final String NAME = "kita";

    static final ElementId TOP_BAR = new ElementId("topbar.container");
    static final ElementId STATUS_BAR = new ElementId("statusbar.container");
    static final ElementId RAIL = new ElementId("rail.container");
    static final ElementId DOCK = new ElementId("dock.container");
    static final ElementId CARD = new ElementId("card.container");
    static final ElementId TAB_BAR = new ElementId("tabbar.container");
    static final ElementId SCRUBBER = new ElementId("scrubber.container");
    static final ElementId OVERLAY = new ElementId("overlay.panel");
    static final ElementId DIALOG = new ElementId("dialog.container");
    static final ElementId MENU = new ElementId("menu.container");
    static final ElementId TITLE = new ElementId("title.label");
    static final ElementId DOCK_TITLE = new ElementId("docktitle.label");
    static final ElementId CARD_TITLE = new ElementId("cardtitle.label");
    static final ElementId HINT = new ElementId("hint.label");
    static final ElementId SCRUBBER_NAME = new ElementId("scrubname.label");
    static final ElementId SCRUBBER_VALUE = new ElementId("scrubvalue.label");
    static final ElementId BUTTON = new ElementId("button");
    static final ElementId PRIMARY = new ElementId("primary.button");
    static final ElementId CHOICE = new ElementId("choice.button");
    static final ElementId CHOSEN = new ElementId("chosen.choice.button");
    static final ElementId SEGMENT = new ElementId("segment.button");
    static final ElementId CHOSEN_SEGMENT = new ElementId("chosen.segment.button");
    static final ElementId ICON_BUTTON = new ElementId("icon.button");
    static final ElementId RAIL_BUTTON = new ElementId("rail.button");
    static final ElementId CHOSEN_RAIL_BUTTON = new ElementId("chosen.rail.button");
    static final ElementId NAMED_RAIL_BUTTON = new ElementId("named.rail.button");
    static final ElementId CHOSEN_NAMED_RAIL_BUTTON = new ElementId("chosen.named.rail.button");
    static final ElementId MENU_ITEM = new ElementId("menuitem.button");
    static final ElementId THUMB = new ElementId("thumb.button");
    static final ElementId CHOSEN_THUMB = new ElementId("chosen.thumb.button");
    /** The vertical slider used as a scroll bar; Lemur names its parts "scroll.slider.range" and so on. */
    static final ElementId SCROLL_BAR = new ElementId("scroll.slider");

    static final ColorRGBA WHITE = rgb(0xFFFFFF);
    static final ColorRGBA INK = rgb(0x141414);
    static final ColorRGBA MUTED = rgb(0x7A7A7A);
    static final ColorRGBA ACCENT = rgb(0xB154F9);
    // The docks' grey; also the background of scrolling dock pages.
    static final ColorRGBA CANVAS = rgb(0xF2F2F2);
    // Space between a dock's edge and its contents.
    static final float DOCK_MARGIN = 12f;
    // Space between a card's edge and its contents, left and right.
    static final float CARD_PADDING = 14f;
    private static final ColorRGBA SOFT = rgb(0xEEEEEE);
    private static final ColorRGBA TRACK = rgb(0xE4E4E4);
    private static final ColorRGBA ACCENT_TINT = rgb(0xF4E9FE);
    private static final ColorRGBA ACCENT_FILL = rgb(0xD7B0FB);
    private static final ColorRGBA CLEAR = new ColorRGBA(0, 0, 0, 0);

    private StudioStyle() {
    }

    static void apply(AssetManager assetManager) {
        BitmapFont body = FontFactory.create(assetManager, "/Fonts/Inter-Regular.ttf", 13);
        BitmapFont small = FontFactory.create(assetManager, "/Fonts/Inter-Regular.ttf", 12);
        BitmapFont tiny = FontFactory.create(assetManager, "/Fonts/Inter-Medium.ttf", 10);
        BitmapFont medium = FontFactory.create(assetManager, "/Fonts/Inter-Medium.ttf", 13);
        BitmapFont heading = FontFactory.create(assetManager, "/Fonts/Inter-Medium.ttf", 15);
        BitmapFont title = FontFactory.create(assetManager, "/Fonts/Inter-Medium.ttf", 18);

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
        all.set("textVAlignment", VAlignment.Center);

        styleText(styles, title, heading, medium, small);
        stylePanels(styles);
        styleButtons(styles, medium, tiny);
        styleSliders(styles);

        styles.setDefaultStyle(NAME);
    }

    private static void styleText(Styles styles, BitmapFont title, BitmapFont heading, BitmapFont medium,
                                  BitmapFont small) {
        styles.getSelector("label", NAME).set("insets", new Insets3f(2, 0, 2, 0));

        Attributes titleText = styles.getSelector(TITLE.getId(), NAME);
        titleText.set("font", title);
        titleText.set("fontSize", 18f);

        Attributes dockTitle = styles.getSelector(DOCK_TITLE.getId(), NAME);
        dockTitle.set("font", heading);
        dockTitle.set("fontSize", 15f);

        Attributes cardTitle = styles.getSelector(CARD_TITLE.getId(), NAME);
        cardTitle.set("font", medium);
        cardTitle.set("fontSize", 13f);
        cardTitle.set("insets", new Insets3f(0, 0, 6, 0));

        Attributes hint = styles.getSelector(HINT.getId(), NAME);
        hint.set("font", small);
        hint.set("fontSize", 12f);
        hint.set("color", MUTED);

        Attributes scrubName = styles.getSelector(SCRUBBER_NAME.getId(), NAME);
        scrubName.set("font", small);
        scrubName.set("fontSize", 12f);
        scrubName.set("color", MUTED);
        Attributes scrubValue = styles.getSelector(SCRUBBER_VALUE.getId(), NAME);
        scrubValue.set("font", medium);
        scrubValue.set("fontSize", 13f);
    }

    private static void stylePanels(Styles styles) {
        // White bars at the top and bottom and the icon rail on the left, around grey docks.
        styles.getSelector(TOP_BAR.getId(), NAME).set("background", new QuadBackgroundComponent(WHITE, 14, 10));
        styles.getSelector(STATUS_BAR.getId(), NAME).set("background", new QuadBackgroundComponent(WHITE, 14, 4));
        styles.getSelector(RAIL.getId(), NAME).set("background", new QuadBackgroundComponent(WHITE, 8, 10));
        styles.getSelector(DOCK.getId(), NAME).set("background",
                new QuadBackgroundComponent(CANVAS, DOCK_MARGIN, DOCK_MARGIN));

        // White cards with soft corners; the bottom inset is the gap to the next card.
        Attributes card = styles.getSelector(CARD.getId(), NAME);
        card.set("background", RoundedShapes.filled(WHITE, 14, CARD_PADDING, 12));
        card.set("insets", new Insets3f(0, 0, 10, 0));

        // A grey track holding tabs or a set of options.
        Attributes track = styles.getSelector(TAB_BAR.getId(), NAME);
        track.set("background", RoundedShapes.filled(TRACK, 11, 3, 3));
        track.set("insets", new Insets3f(2, 0, 8, 0));

        styles.getSelector(SCRUBBER.getId(), NAME).set("insets", new Insets3f(0, 0, 8, 0));

        // Windows that open over the studio (help, bug report, credits) and the small Help menu.
        styles.getSelector(DIALOG.getId(), NAME).set("background", RoundedShapes.filled(WHITE, 18, 22, 18));
        styles.getSelector(MENU.getId(), NAME).set("background", RoundedShapes.filled(WHITE, 12, 6, 6));

        // Text the user types: a light grey box, like the other inputs.
        Attributes field = styles.getSelector("textField", NAME);
        field.set("background", RoundedShapes.filled(SOFT, 8, 10, 8));
        field.set("insets", new Insets3f(4, 0, 10, 0));
        // Typing starts at the top of a box, as in any text editor (the style's default is centred).
        field.set("textVAlignment", VAlignment.Top);
    }

    private static void styleButtons(Styles styles, BitmapFont medium, BitmapFont tiny) {
        // Ordinary buttons: light grey, rounded, purple text on hover.
        Attributes button = styles.getSelector("button", NAME);
        button.set("font", medium);
        button.set("background", RoundedShapes.filled(SOFT, 10, 12, 7));
        button.set("insets", new Insets3f(2, 2, 2, 2));
        button.set("highlightColor", ACCENT);
        button.set("focusColor", INK);

        // The main action: a black pill with white text.
        Attributes primary = styles.getSelector(PRIMARY.getId(), NAME);
        primary.set("background", RoundedShapes.filled(INK, 16, 16, 8));
        primary.set("color", WHITE);
        primary.set("highlightColor", rgb(0xD9B3FC));
        primary.set("focusColor", WHITE);

        // Options to pick from (objects, lights): grey until chosen, then purple.
        styles.getSelector(CHOICE.getId(), NAME).set("background", RoundedShapes.filled(SOFT, 10, 10, 7));
        Attributes chosen = styles.getSelector(CHOSEN.getId(), NAME);
        chosen.set("background", RoundedShapes.filled(ACCENT_TINT, 10, 10, 7));
        chosen.set("color", ACCENT);
        chosen.set("focusColor", ACCENT);

        // Segmented switches and tabs: plain text on a grey track; the picked one is a white chip.
        Attributes segment = styles.getSelector(SEGMENT.getId(), NAME);
        segment.set("background", RoundedShapes.filled(CLEAR, 8, 9, 5));
        segment.set("color", MUTED);
        segment.set("focusColor", MUTED);
        segment.set("textHAlignment", HAlignment.Center);
        segment.set("insets", new Insets3f(0, 0, 0, 0));
        Attributes chosenSegment = styles.getSelector(CHOSEN_SEGMENT.getId(), NAME);
        chosenSegment.set("background", RoundedShapes.filled(WHITE, 8, 9, 5));
        chosenSegment.set("color", INK);
        chosenSegment.set("focusColor", INK);

        // Icon-only buttons: no background until hovered (the icon turns purple).
        Attributes icon = styles.getSelector(ICON_BUTTON.getId(), NAME);
        icon.set("background", RoundedShapes.filled(CLEAR, 8, 6, 5));
        icon.set("insets", new Insets3f(0, 1, 0, 1));

        // The side rails: big icon buttons, with an optional small name under the icon; the open dock's is purple.
        Attributes rail = styles.getSelector(RAIL_BUTTON.getId(), NAME);
        rail.set("background", RoundedShapes.filled(CLEAR, 10, 10, 9));
        rail.set("insets", new Insets3f(2, 0, 2, 0));
        rail.set("font", tiny);
        rail.set("fontSize", 10f);
        rail.set("color", MUTED);
        Attributes chosenRail = styles.getSelector(CHOSEN_RAIL_BUTTON.getId(), NAME);
        chosenRail.set("background", RoundedShapes.filled(ACCENT_TINT, 10, 10, 9));
        chosenRail.set("color", ACCENT);
        // With a name under the icon, little side padding, so the name has the rail's width.
        styles.getSelector(NAMED_RAIL_BUTTON.getId(), NAME).set("background", RoundedShapes.filled(CLEAR, 10, 2, 6));
        Attributes chosenNamed = styles.getSelector(CHOSEN_NAMED_RAIL_BUTTON.getId(), NAME);
        chosenNamed.set("background", RoundedShapes.filled(ACCENT_TINT, 10, 2, 6));
        chosenNamed.set("color", ACCENT);

        // Backdrop thumbnails: the picture itself, with a purple outline when it is showing.
        Attributes thumb = styles.getSelector(THUMB.getId(), NAME);
        thumb.set("background", RoundedShapes.filled(CLEAR, 8, 3, 3));
        thumb.set("insets", new Insets3f(1, 1, 1, 1));
        styles.getSelector(CHOSEN_THUMB.getId(), NAME).set("background", RoundedShapes.outlined(ACCENT, 8, 3, 3));

        // Menu entries: plain rows, purple text under the mouse.
        Attributes menuItem = styles.getSelector(MENU_ITEM.getId(), NAME);
        menuItem.set("background", RoundedShapes.filled(CLEAR, 8, 10, 8));
        menuItem.set("insets", new Insets3f(0, 0, 0, 0));
    }

    private static void styleSliders(Styles styles) {
        // The scrubber's bar: a grey rounded track that fills with purple up to the value.
        styles.getSelector("progress.container", NAME).set("background", RoundedShapes.filled(TRACK, 8, 0, 0));
        styles.getSelector("progress.value", NAME).set("background", RoundedShapes.filled(ACCENT_FILL, 8, 0, 0));
        styles.getSelector("progress.label", NAME).set("text", "");

        // The scroll bar: a thin upright track with a round purple handle, without step buttons.
        Attributes range = styles.getSelector(SCROLL_BAR.getId() + ".range", NAME);
        range.set("background", RoundedShapes.filled(TRACK, 2, 0, 0));
        range.set("insets", new Insets3f(2, 6, 2, 6));
        Attributes thumb = styles.getSelector(SCROLL_BAR.getId() + ".thumb.button", NAME);
        thumb.set("background", RoundedShapes.filled(ACCENT, 7, 0, 0));
        thumb.set("text", "");
        thumb.set("insets", new Insets3f(0, 0, 0, 0));
        thumb.set("preferredSize", new Vector3f(14, 14, 0));
        for (String end : new String[] {"up.button", "down.button"}) {
            Attributes step = styles.getSelector(SCROLL_BAR.getId() + "." + end, NAME);
            step.set("background", RoundedShapes.filled(CLEAR, 2, 0, 0));
            step.set("text", "");
            step.set("insets", new Insets3f(0, 0, 0, 0));
            step.set("preferredSize", new Vector3f(14, 2, 0));
        }
    }

    // Hex colours are screen (sRGB) colours; the engine blends in linear, so convert or black text comes out grey.
    static ColorRGBA rgb(int hex) {
        return new ColorRGBA().setAsSrgb(
                ((hex >> 16) & 0xFF) / 255f, ((hex >> 8) & 0xFF) / 255f, (hex & 0xFF) / 255f, 1f);
    }
}
