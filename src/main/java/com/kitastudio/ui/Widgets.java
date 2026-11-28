package com.kitastudio.ui;

import com.jme3.font.BitmapFont;
import com.jme3.math.ColorRGBA;
import com.jme3.math.Vector3f;
import com.jme3.math.Vector2f;
import com.jme3.texture.Texture2D;
import com.jme3.texture.plugins.AWTLoader;
import com.kitastudio.lights.Equipment;
import com.simsilica.lemur.Axis;
import com.simsilica.lemur.Button;
import com.simsilica.lemur.Container;
import com.simsilica.lemur.GuiGlobals;
import com.simsilica.lemur.FillMode;
import com.simsilica.lemur.Label;
import com.simsilica.lemur.Panel;
import com.simsilica.lemur.event.PopupState;
import com.simsilica.lemur.component.IconComponent;
import com.simsilica.lemur.component.SpringGridLayout;
import com.simsilica.lemur.style.ElementId;
import com.simsilica.lemur.HAlignment;
import com.simsilica.lemur.Insets3f;
import com.simsilica.lemur.VAlignment;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.util.HashMap;
import java.util.Map;
import java.util.function.Consumer;
import java.util.function.IntConsumer;

/** Building blocks shared by the docks, so every panel looks and behaves the same. */
final class Widgets {

    // Swatch pictures, made once per colour and shared, so redrawing a panel makes no new textures.
    private static final Map<ColorRGBA, Texture2D> SWATCHES = new HashMap<>();
    // Drawn at twice the size shown, so the rounded corners stay smooth.
    private static final int SWATCH_PIXELS = 28;
    private static final ColorRGBA DIM = new ColorRGBA(0f, 0f, 0f, 0.35f);
    // The narrowest a card's contents get: the library dock's (the inspector is wider, even with its scroll bar).
    static final float CARD_TEXT_WIDTH = Workspace.LIBRARY - 2 * (StudioStyle.DOCK_MARGIN + StudioStyle.CARD_PADDING);
    // Room for one of two buttons sharing a card row (SpringGridLayout leaves no gap; button insets count in their size).
    static final float HALF_CARD_WIDTH = CARD_TEXT_WIDTH / 2;
    // Room for a list row beside a ScrollingList's scroll bar (14-px handle plus 6-px insets each side).
    private static final float LIST_ROW_WIDTH = CARD_TEXT_WIDTH - 26f;

    private Widgets() {
    }

    static IconComponent swatch(ColorRGBA colour) {
        Texture2D texture = SWATCHES.computeIfAbsent(colour, Widgets::drawSwatch);
        IconComponent icon = new IconComponent(texture, new Vector2f(0.5f, 0.5f), 0f, 0f, 0.01f, false);
        icon.setMargin(8f, 0f);
        return icon;
    }

    private static Texture2D drawSwatch(ColorRGBA colour) {
        BufferedImage picture = new BufferedImage(SWATCH_PIXELS, SWATCH_PIXELS, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = picture.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setColor(new Color(colour.r, colour.g, colour.b));
        g.fillRoundRect(1, 1, SWATCH_PIXELS - 2, SWATCH_PIXELS - 2, 10, 10);
        // The edge keeps pale colours (warm, yellow) visible on a light button.
        g.setColor(new Color(0, 0, 0, 60));
        g.drawRoundRect(1, 1, SWATCH_PIXELS - 3, SWATCH_PIXELS - 3, 10, 10);
        g.dispose();
        return new Texture2D(new AWTLoader().load(picture, true));
    }

    static Container row() {
        return new Container(new SpringGridLayout(Axis.X, Axis.Y, FillMode.First, FillMode.Even));
    }

    static Container evenRow() {
        return new Container(new SpringGridLayout(Axis.X, Axis.Y, FillMode.Even, FillMode.Even));
    }

    static Container card(Container parent, String title) {
        Container card = parent.addChild(new Container(StudioStyle.CARD));
        Label titleLabel = card.addChild(new Label(title, StudioStyle.CARD_TITLE));
        shorten(titleLabel, CARD_TEXT_WIDTH);
        return card;
    }

    static Label hint(Container parent, String text) {
        Label label = parent.addChild(new Label(text, StudioStyle.HINT));
        wrap(label, CARD_TEXT_WIDTH);
        return label;
    }

    /** Shortens with "…" until the whole label (icon and padding too) fits {@code width}. */
    static void shorten(Label label, float width) {
        String text = label.getText();
        int keep = text.length();
        while (keep > 1 && label.getPreferredSize().x > width) {
            keep--;
            label.setText(text.substring(0, keep).stripTrailing() + "\u2026");
        }
    }

    static void wrap(Label label, float width) {
        float extra = label.getPreferredSize().x - width;
        if (extra > 0) {
            BitmapFont font = label.getFont();
            float textWidth = font.getLineWidth(label.getText()) * label.getFontSize() / font.getCharSet().getRenderedSize();
            label.setMaxWidth(textWidth - extra);
        }
    }

    static Container showDialog(String title, float width, Consumer<Container> fill) {
        PopupState popups = GuiGlobals.getInstance().getPopupState();
        Container dialog = new Container(StudioStyle.DIALOG);
        Container header = dialog.addChild(row());
        header.addChild(new Label(title, StudioStyle.DOCK_TITLE));
        Button close = header.addChild(iconButton(Icon.CLOSE));
        close.addClickCommands(source -> popups.closePopup(dialog));
        fill.accept(dialog);
        dialog.setPreferredSize(new Vector3f(width, dialog.getPreferredSize().y, 0));
        popups.showModalPopup(dialog, DIM);
        popups.centerInGui(dialog);
        return dialog;
    }

    // Matches the dialog background's side padding (StudioStyle: RoundedShapes.filled(SURFACE, 18, 22, 18)).
    static final float DIALOG_PADDING = 22f;
    private static final float DIALOG_BUTTON_GAP = 8f;

    /** A dialog's action buttons, all the same width and spread across the dialog, the main action last. */
    static Container buttonRow(Container dialog, float dialogWidth, Button... buttons) {
        Container row = dialog.addChild(new Container(
                new SpringGridLayout(Axis.X, Axis.Y, FillMode.None, FillMode.Even)));
        row.setInsets(new Insets3f(16, 0, 0, 0));
        float inner = dialogWidth - 2 * DIALOG_PADDING;
        float each = (inner - DIALOG_BUTTON_GAP * (buttons.length - 1)) / buttons.length;
        for (int i = 0; i < buttons.length; i++) {
            Button button = row.addChild(buttons[i]);
            float gap = i == 0 ? 0 : DIALOG_BUTTON_GAP;
            button.setInsets(new Insets3f(0, gap, 0, 0));
            // A panel's preferred size includes its insets.
            button.setPreferredSize(new Vector3f(each + gap, button.getPreferredSize().y, 0));
        }
        return row;
    }

    static Button iconButton(Icon icon) {
        Button button = new Button("", StudioStyle.ICON_BUTTON);
        button.setIcon(Icons.component(icon, StudioStyle.MUTED));
        return button;
    }

    static Button button(Icon icon, String text, ElementId look) {
        Button button = new Button(text, look);
        button.setIcon(Icons.component(icon, look == StudioStyle.PRIMARY ? StudioStyle.SURFACE
                : look == StudioStyle.CHOSEN ? StudioStyle.ACCENT : StudioStyle.INK));
        return button;
    }

    /** A side rail button, purple while open; a null {@code name} shows the icon alone. */
    static Button railButton(Icon icon, String name, boolean open) {
        Button button = new Button(name == null ? "" : name, name == null
                ? (open ? StudioStyle.CHOSEN_RAIL_BUTTON : StudioStyle.RAIL_BUTTON)
                : (open ? StudioStyle.CHOSEN_NAMED_RAIL_BUTTON : StudioStyle.NAMED_RAIL_BUTTON));
        IconComponent mark = Icons.component(icon, open ? StudioStyle.ACCENT : StudioStyle.MUTED);
        if (name != null) {
            mark.setHAlignment(HAlignment.Center);
            mark.setVAlignment(VAlignment.Top);
            mark.setMargin(0f, 2f);
            button.setTextHAlignment(HAlignment.Center);
        }
        button.setIcon(mark);
        return button;
    }

    /** A list row; a null {@code onRemove} hides the bin. */
    static Panel listRow(Icon icon, String name, boolean chosen, Runnable onChoose, Runnable onRemove) {
        Container row = row();
        Button choose = row.addChild(button(icon, name, chosen ? StudioStyle.CHOSEN : StudioStyle.CHOICE));
        choose.addClickCommands(source -> onChoose.run());
        addRemove(row, onRemove);
        shorten(choose, LIST_ROW_WIDTH - (row.getPreferredSize().x - choose.getPreferredSize().x));
        return row;
    }

    /** A list row with a padlock before the bin. */
    static Panel listRow(Icon icon, String name, boolean chosen, Runnable onChoose, Runnable onRemove,
                         boolean locked, Runnable onLock) {
        Container row = row();
        Button choose = row.addChild(button(icon, name, chosen ? StudioStyle.CHOSEN : StudioStyle.CHOICE));
        choose.addClickCommands(source -> onChoose.run());
        Button lock = row.addChild(new Button("", StudioStyle.ICON_BUTTON));
        lock.setIcon(Icons.component(locked ? Icon.LOCK : Icon.UNLOCK,
                locked ? StudioStyle.ACCENT : StudioStyle.MUTED));
        lock.addClickCommands(source -> onLock.run());
        addRemove(row, onRemove);
        shorten(choose, LIST_ROW_WIDTH - (row.getPreferredSize().x - choose.getPreferredSize().x));
        return row;
    }

    private static void addRemove(Container row, Runnable onRemove) {
        if (onRemove != null) {
            Button remove = row.addChild(iconButton(Icon.TRASH));
            remove.addClickCommands(source -> onRemove.run());
        }
    }

    interface ChipPick {
        /** @param index the colour's index, or the number of colours for the custom (wheel) chip */
        void picked(int index, Button chip);
    }

    /** Colour chips plus a custom palette chip; {@code chosen} is an index, or {@code colours.length} for custom. */
    static Container colourChips(Container parent, ColorRGBA[] colours, int chosen, ChipPick onPick) {
        Container grid = parent.addChild(new Container(
                new SpringGridLayout(Axis.Y, Axis.X, FillMode.Even, FillMode.Even)));
        grid.setInsets(new Insets3f(6, 0, 8, 0));
        Button[] chips = new Button[colours.length + 1];
        float widest = 1f;
        for (int i = 0; i < chips.length; i++) {
            int index = i;
            Button chip = new Button("", i == chosen ? StudioStyle.CHOSEN : StudioStyle.CHOICE);
            IconComponent icon = i == colours.length
                    ? Icons.component(Icon.PALETTE, StudioStyle.MUTED)
                    : swatch(colours[i]);
            icon.setHAlignment(HAlignment.Center);
            icon.setMargin(0f, 0f);
            chip.setIcon(icon);
            chip.addClickCommands(source -> onPick.picked(index, chip));
            chips[i] = chip;
            widest = Math.max(widest, chip.getPreferredSize().x);
        }
        // As many to a row as fit, then spread evenly: nine chips that need two rows go five and four.
        int fit = Math.max(1, (int) (CARD_TEXT_WIDTH / widest));
        int rows = (chips.length + fit - 1) / fit;
        int perRow = (chips.length + rows - 1) / rows;
        for (int i = 0; i < chips.length; i++) {
            grid.addChild(chips[i], i / perRow, i % perRow);
        }
        return grid;
    }

    /** A segmented switch; clicking rebuilds it and tells {@code onPick} the index. */
    static void options(Container target, String[] names, int picked, IntConsumer onPick) {
        target.clearChildren();
        for (int i = 0; i < names.length; i++) {
            int index = i;
            Button option = target.addChild(new Button(names[i],
                    i == picked ? StudioStyle.CHOSEN_SEGMENT : StudioStyle.SEGMENT));
            option.addClickCommands(source -> {
                options(target, names, index, onPick);
                onPick.accept(index);
            });
        }
    }

    static Container optionsTrack(Container parent) {
        return parent.addChild(new Container(new SpringGridLayout(Axis.X, Axis.Y, FillMode.Even, FillMode.Even),
                StudioStyle.TAB_BAR));
    }

    static Icon iconFor(Equipment equipment) {
        return switch (equipment) {
            case SOFTBOX -> Icon.SQUARE;
            case SPOTLIGHT -> Icon.FLASHLIGHT;
            case BARE_BULB -> Icon.LIGHTBULB;
            case SUN -> Icon.SUN;
            case REFLECTOR -> Icon.DISC;
        };
    }
}
