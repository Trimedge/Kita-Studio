package com.kitastudio.ui;

import com.jme3.asset.AssetManager;
import com.jme3.font.BitmapFont;
import com.jme3.math.ColorRGBA;
import com.jme3.math.Vector3f;
import com.jme3.scene.Node;
import com.jme3.scene.Spatial;
import com.simsilica.lemur.Button;
import com.simsilica.lemur.GuiGlobals;
import com.simsilica.lemur.Label;
import com.simsilica.lemur.Panel;
import com.simsilica.lemur.TextField;
import com.simsilica.lemur.HAlignment;
import com.simsilica.lemur.Insets3f;
import com.simsilica.lemur.VAlignment;
import com.simsilica.lemur.component.IconComponent;
import com.simsilica.lemur.component.QuadBackgroundComponent;
import com.simsilica.lemur.core.GuiComponent;
import com.simsilica.lemur.style.Attributes;
import com.simsilica.lemur.style.ElementId;
import com.simsilica.lemur.style.Styles;
import java.util.ArrayList;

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

    static final ColorRGBA CANVAS = rgb(0xF2F2F2);
    static final ColorRGBA SURFACE = rgb(0xFFFFFF);
    static final ColorRGBA INK = rgb(0x141414);
    static final ColorRGBA MUTED = rgb(0x7A7A7A);
    static final ColorRGBA SOFT = rgb(0xEEEEEE);
    static final ColorRGBA ACCENT = rgb(0xB154F9);
    static final ColorRGBA TRACK = rgb(0xE4E4E4);
    static final ColorRGBA RAISED = rgb(0xFFFFFF);
    static final ColorRGBA ACCENT_TINT = rgb(0xF4E9FE);
    static final ColorRGBA ACCENT_FILL = rgb(0xD7B0FB);
    static final ColorRGBA PRIMARY_HOVER_TEXT = rgb(0xD9B3FC);
    static final float DOCK_MARGIN = 12f;
    static final float CARD_PADDING = 14f;
    private static final ColorRGBA CLEAR = new ColorRGBA(0, 0, 0, 0);
    private static BitmapFont mediumFont;
    private static BitmapFont tinyFont;

    private StudioStyle() {
    }

    static void apply(AssetManager assetManager) {
        paint(AppTheme.current());
        BitmapFont body = FontFactory.create(assetManager, "/Fonts/Inter-Regular.ttf", 13);
        BitmapFont small = FontFactory.create(assetManager, "/Fonts/Inter-Regular.ttf", 12);
        BitmapFont tiny = FontFactory.create(assetManager, "/Fonts/Inter-Medium.ttf", 10);
        BitmapFont medium = FontFactory.create(assetManager, "/Fonts/Inter-Medium.ttf", 13);
        BitmapFont heading = FontFactory.create(assetManager, "/Fonts/Inter-Medium.ttf", 15);
        BitmapFont title = FontFactory.create(assetManager, "/Fonts/Inter-Medium.ttf", 18);
        mediumFont = medium;
        tinyFont = tiny;

        Styles styles = GuiGlobals.getInstance().getStyles();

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

    /** Writes the palette into the colour objects the styles already point at. */
    static void paint(ThemePalette palette) {
        write(CANVAS, palette.canvas);
        write(SURFACE, palette.surface);
        write(INK, palette.ink);
        write(MUTED, palette.muted);
        write(SOFT, palette.soft);
        write(ACCENT, palette.accent);
        write(TRACK, palette.track);
        write(RAISED, palette.raised);
        write(ACCENT_TINT, palette.accentTint);
        write(ACCENT_FILL, palette.accentFill);
        write(PRIMARY_HOVER_TEXT, palette.primaryHoverText);
    }

    private static int themeVersion;

    /** Counts theme switches; a page cached before a switch is refreshed when it is next shown. */
    static int themeVersion() {
        return themeVersion;
    }

    /** Rebuilds the style attributes from the palette just painted. Call once per switch, before {@link #refreshTree}. */
    static void rebuildStyles() {
        Styles styles = GuiGlobals.getInstance().getStyles();
        stylePanels(styles);
        styleButtons(styles, mediumFont, tinyFont);
        styleSliders(styles);
        themeVersion++;
    }

    /** Pushes the current palette onto elements already built. Touches colours and backgrounds only, never insets, sizes or fonts. */
    static void refreshTree(Spatial spatial) {
        if (spatial instanceof Panel panel) {
            refreshColours(panel);
        }
        if (spatial instanceof Node node) {
            for (Spatial child : new ArrayList<>(node.getChildren())) {
                refreshTree(child);
            }
        }
    }

    private static void refreshColours(Panel panel) {
        if (panel.getElementId() != null) {
            Attributes attrs = GuiGlobals.getInstance().getStyles().getAttributes(panel.getElementId(), NAME);
            GuiComponent background = attrs.get("background", GuiComponent.class, false);
            // A background the code removed (CameraTabs) stays removed.
            if (background != null && panel.getBackground() != null) {
                panel.setBackground(background.clone());
            }
            if (panel instanceof Label label) {
                setIfPresent(attrs, "color", true, color -> label.setColor(color.clone()));
            }
            if (panel instanceof Button button) {
                setIfPresent(attrs, "highlightColor", false, color -> button.setHighlightColor(color.clone()));
                setIfPresent(attrs, "focusColor", false, color -> button.setFocusColor(color.clone()));
            }
            if (panel instanceof TextField field) {
                setIfPresent(attrs, "color", true, color -> field.setColor(color.clone()));
            }
        }
        // Icons hold the shared palette colour objects that paint already changed; setting them again makes the material re-read them.
        if (panel instanceof Label label && label.getIcon() instanceof IconComponent icon) {
            icon.setColor(icon.getColor());
        }
    }

    private static void setIfPresent(Attributes attrs, String name, boolean lookupDefault,
                                     java.util.function.Consumer<ColorRGBA> setter) {
        ColorRGBA color = attrs.get(name, ColorRGBA.class, lookupDefault);
        if (color != null) {
            setter.accept(color);
        }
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
        styles.getSelector(TOP_BAR.getId(), NAME).set("background", new QuadBackgroundComponent(SURFACE, 14, 10));
        styles.getSelector(STATUS_BAR.getId(), NAME).set("background", new QuadBackgroundComponent(SURFACE, 14, 4));
        styles.getSelector(RAIL.getId(), NAME).set("background", new QuadBackgroundComponent(SURFACE, 8, 10));
        styles.getSelector(DOCK.getId(), NAME).set("background",
                new QuadBackgroundComponent(CANVAS, DOCK_MARGIN, DOCK_MARGIN));

        Attributes card = styles.getSelector(CARD.getId(), NAME);
        card.set("background", RoundedShapes.filled(SURFACE, 14, CARD_PADDING, 12));
        card.set("insets", new Insets3f(0, 0, 10, 0));

        Attributes track = styles.getSelector(TAB_BAR.getId(), NAME);
        track.set("background", RoundedShapes.filled(TRACK, 11, 3, 3));
        track.set("insets", new Insets3f(2, 0, 8, 0));

        styles.getSelector(SCRUBBER.getId(), NAME).set("insets", new Insets3f(0, 0, 8, 0));

        styles.getSelector(DIALOG.getId(), NAME).set("background", RoundedShapes.filled(SURFACE, 18, 22, 18));
        styles.getSelector(MENU.getId(), NAME).set("background", RoundedShapes.filled(SURFACE, 12, 6, 6));

        Attributes field = styles.getSelector("textField", NAME);
        field.set("background", RoundedShapes.filled(SOFT, 8, 10, 8));
        field.set("insets", new Insets3f(4, 0, 10, 0));
        // Typing starts at the top of a box, as in any text editor (the style's default is centred).
        field.set("textVAlignment", VAlignment.Top);
    }

    private static void styleButtons(Styles styles, BitmapFont medium, BitmapFont tiny) {
        Attributes button = styles.getSelector("button", NAME);
        button.set("font", medium);
        button.set("background", RoundedShapes.filled(SOFT, 10, 12, 7));
        button.set("insets", new Insets3f(2, 2, 2, 2));
        button.set("highlightColor", ACCENT);
        button.set("focusColor", INK);

        Attributes primary = styles.getSelector(PRIMARY.getId(), NAME);
        primary.set("background", RoundedShapes.filled(INK, 16, 16, 8));
        primary.set("color", SURFACE);
        primary.set("highlightColor", PRIMARY_HOVER_TEXT);
        primary.set("focusColor", SURFACE);

        styles.getSelector(CHOICE.getId(), NAME).set("background", RoundedShapes.filled(SOFT, 10, 10, 7));
        Attributes chosen = styles.getSelector(CHOSEN.getId(), NAME);
        chosen.set("background", RoundedShapes.filled(ACCENT_TINT, 10, 10, 7));
        chosen.set("color", ACCENT);
        chosen.set("focusColor", ACCENT);

        Attributes segment = styles.getSelector(SEGMENT.getId(), NAME);
        segment.set("background", RoundedShapes.filled(CLEAR, 8, 9, 5));
        segment.set("color", MUTED);
        segment.set("focusColor", MUTED);
        segment.set("textHAlignment", HAlignment.Center);
        segment.set("insets", new Insets3f(0, 0, 0, 0));
        Attributes chosenSegment = styles.getSelector(CHOSEN_SEGMENT.getId(), NAME);
        chosenSegment.set("background", RoundedShapes.filled(RAISED, 8, 9, 5));
        chosenSegment.set("color", INK);
        chosenSegment.set("focusColor", INK);

        Attributes icon = styles.getSelector(ICON_BUTTON.getId(), NAME);
        icon.set("background", RoundedShapes.filled(CLEAR, 8, 6, 5));
        icon.set("insets", new Insets3f(0, 1, 0, 1));

        Attributes rail = styles.getSelector(RAIL_BUTTON.getId(), NAME);
        rail.set("background", RoundedShapes.filled(CLEAR, 10, 10, 9));
        rail.set("insets", new Insets3f(2, 0, 2, 0));
        rail.set("font", tiny);
        rail.set("fontSize", 10f);
        rail.set("color", MUTED);
        Attributes chosenRail = styles.getSelector(CHOSEN_RAIL_BUTTON.getId(), NAME);
        chosenRail.set("background", RoundedShapes.filled(ACCENT_TINT, 10, 10, 9));
        chosenRail.set("color", ACCENT);
        styles.getSelector(NAMED_RAIL_BUTTON.getId(), NAME).set("background", RoundedShapes.filled(CLEAR, 10, 2, 6));
        Attributes chosenNamed = styles.getSelector(CHOSEN_NAMED_RAIL_BUTTON.getId(), NAME);
        chosenNamed.set("background", RoundedShapes.filled(ACCENT_TINT, 10, 2, 6));
        chosenNamed.set("color", ACCENT);

        Attributes thumb = styles.getSelector(THUMB.getId(), NAME);
        thumb.set("background", RoundedShapes.filled(CLEAR, 8, 3, 3));
        thumb.set("insets", new Insets3f(1, 1, 1, 1));
        styles.getSelector(CHOSEN_THUMB.getId(), NAME).set("background", RoundedShapes.outlined(ACCENT, 8, 3, 3));

        Attributes menuItem = styles.getSelector(MENU_ITEM.getId(), NAME);
        menuItem.set("background", RoundedShapes.filled(CLEAR, 8, 10, 8));
        menuItem.set("insets", new Insets3f(0, 0, 0, 0));
    }

    private static void styleSliders(Styles styles) {
        styles.getSelector("progress.container", NAME).set("background", RoundedShapes.filled(TRACK, 8, 0, 0));
        styles.getSelector("progress.value", NAME).set("background", RoundedShapes.filled(ACCENT_FILL, 8, 0, 0));
        styles.getSelector("progress.label", NAME).set("text", "");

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

    private static void write(ColorRGBA color, int hex) {
        color.setAsSrgb(((hex >> 16) & 0xFF) / 255f, ((hex >> 8) & 0xFF) / 255f, (hex & 0xFF) / 255f, 1f);
    }
}
