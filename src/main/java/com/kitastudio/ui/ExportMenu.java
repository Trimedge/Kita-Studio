package com.kitastudio.ui;

import com.jme3.math.ColorRGBA;
import com.jme3.math.Vector3f;
import com.kitastudio.io.PictureFormat;
import com.simsilica.lemur.Button;
import com.simsilica.lemur.Container;
import com.simsilica.lemur.GuiGlobals;
import com.simsilica.lemur.Insets3f;
import com.simsilica.lemur.Label;
import com.simsilica.lemur.TextField;
import com.simsilica.lemur.event.PopupState;

/**
 * The export options popup in the top bar: format, JPG quality, size, shot details, and the copy and
 * export-all actions. The options last until the studio closes; they are not part of the scene.
 */
final class ExportMenu {

    // Export sizes: the longest side in pixels, or 0 for "the size of the view on screen".
    static final int[] SIZES = {0, 1920, 2560, 3840};
    static final String[] SIZE_NAMES = {"View", "HD", "2K", "4K"};
    static final int MIN_CUSTOM_SIZE = 256;
    // The spec's "up to 4K".
    static final int MAX_SIZE = 3840;

    private static final String[] FORMAT_NAMES = {"PNG", "JPG"};
    private static final String[] DETAIL_NAMES = {"Leave out", "Include"};
    private static final float DEFAULT_JPG_QUALITY = 90f;
    private static final float MENU_WIDTH = 320f;
    private static final float DIALOG_WIDTH = 360f;
    private static final float TEXT_WIDTH = DIALOG_WIDTH - 44f;
    // An invisible check on an unchosen item keeps its text lined up with chosen ones.
    private static final ColorRGBA HIDDEN = new ColorRGBA(0f, 0f, 0f, 0f);

    private final Workspace workspace;
    // The open popup's slider, or the last one shown; read every frame by update().
    private Scrubber jpgQuality;

    ExportMenu(Workspace workspace) {
        this.workspace = workspace;
    }

    private static PopupState popups() {
        return GuiGlobals.getInstance().getPopupState();
    }

    /** The size's short name, such as "HD", or "3000 px" for a custom size. */
    static String sizeName(int size) {
        int index = indexOfSize(size);
        return index >= 0 ? SIZE_NAMES[index] : size + " px";
    }

    private static int indexOfSize(int size) {
        for (int i = 0; i < SIZES.length; i++) {
            if (SIZES[i] == size) {
                return i;
            }
        }
        return -1;
    }

    /** Opens the menu just below {@code anchor} (the export choice button); a click anywhere else closes it. */
    void open(Button anchor) {
        Container menu = new Container(StudioStyle.MENU);

        menu.addChild(new Label("Format", StudioStyle.HINT));
        Widgets.options(Widgets.optionsTrack(menu), FORMAT_NAMES, workspace.exportOptions().format().ordinal(),
                index -> workspace.setExportFormat(PictureFormat.values()[index]));
        jpgQuality = new Scrubber(menu, "JPG quality", "%.0f%%", 50, 100, DEFAULT_JPG_QUALITY, 5);
        jpgQuality.show(Math.round(workspace.exportOptions().jpgQuality() * 100));

        menu.addChild(new Label("Size", StudioStyle.HINT));
        Container sizes = Widgets.optionsTrack(menu);
        boolean custom = indexOfSize(workspace.exportSize()) < 0;
        Button customItem = menu.addChild(new Button(
                custom ? "Custom: " + workspace.exportSize() + " px\u2026" : "Custom size\u2026",
                StudioStyle.MENU_ITEM));
        customItem.setIcon(Icons.component(Icon.CHECK, custom ? StudioStyle.ACCENT : HIDDEN));
        customItem.addClickCommands(source -> {
            popups().closePopup(menu);
            showCustomSize();
        });
        Widgets.options(sizes, SIZE_NAMES, indexOfSize(workspace.exportSize()), index -> {
            workspace.setExportSize(SIZES[index]);
            customItem.setText("Custom size\u2026");
            customItem.setIcon(Icons.component(Icon.CHECK, HIDDEN));
        });

        menu.addChild(new Label("Shot details", StudioStyle.HINT));
        Widgets.options(Widgets.optionsTrack(menu), DETAIL_NAMES, workspace.isShotDetailsOn() ? 1 : 0,
                index -> workspace.setShotDetails(index == 1));
        Label about = menu.addChild(new Label("Lens, exposure and lights, stored inside the file.",
                StudioStyle.HINT));
        about.setMaxWidth(MENU_WIDTH - 24f);

        addAction(menu, Icon.COPY, "Copy picture to clipboard", workspace::copyPicture);
        addAction(menu, Icon.CAMERA, "Export all saved views (" + workspace.views.getAll().size() + ")\u2026",
                workspace::exportSavedViews);

        menu.setPreferredSize(new Vector3f(MENU_WIDTH, menu.getPreferredSize().y, 0));
        // Line the menu's right edge up with the button's, just under it, and keep it on screen.
        Vector3f corner = anchor.getWorldTranslation();
        float x = Math.max(8f, corner.x + anchor.getSize().x - MENU_WIDTH);
        menu.setLocalTranslation(x, corner.y - anchor.getSize().y - 6f, 0f);
        popups().showPopup(menu);
    }

    /** Passes slider changes on; call every frame. Not undo history: export options are not scene edits. */
    void update() {
        if (jpgQuality != null && jpgQuality.changed()) {
            workspace.setJpgQuality(jpgQuality.value() / 100f);
        }
    }

    private void addAction(Container menu, Icon icon, String text, Runnable action) {
        Button item = menu.addChild(new Button(text, StudioStyle.MENU_ITEM));
        item.setIcon(Icons.component(icon, StudioStyle.MUTED));
        item.addClickCommands(source -> {
            popups().closePopup(menu);
            action.run();
        });
    }

    private void showCustomSize() {
        int current = workspace.exportSize();
        String start = indexOfSize(current) < 0 ? Integer.toString(current) : "3000";

        Widgets.showDialog("Custom export size", DIALOG_WIDTH, dialog -> {
            Label hint = dialog.addChild(new Label(
                    "Type the long side of the picture in pixels, from " + MIN_CUSTOM_SIZE + " to " + MAX_SIZE
                            + ". The short side follows the crop shape.",
                    StudioStyle.HINT));
            hint.setMaxWidth(TEXT_WIDTH);

            TextField field = dialog.addChild(new TextField(start));
            field.setInsets(new Insets3f(10, 0, 0, 0));
            Label status = dialog.addChild(new Label("", StudioStyle.HINT));
            status.setMaxWidth(TEXT_WIDTH);

            Container buttons = dialog.addChild(Widgets.evenRow());
            buttons.setInsets(new Insets3f(14, 0, 0, 0));
            Button cancel = buttons.addChild(Widgets.button(Icon.CLOSE, "Cancel", StudioStyle.CHOICE));
            cancel.addClickCommands(source -> popups().closePopup(dialog));
            Button use = buttons.addChild(Widgets.button(Icon.CHECK, "Use size", StudioStyle.PRIMARY));
            use.addClickCommands(source -> {
                int size;
                try {
                    size = Integer.parseInt(field.getText().strip());
                } catch (NumberFormatException e) {
                    size = -1;
                }
                if (size < MIN_CUSTOM_SIZE || size > MAX_SIZE) {
                    status.setText("Type a whole number from " + MIN_CUSTOM_SIZE + " to " + MAX_SIZE + ".");
                    return;
                }
                popups().closePopup(dialog);
                workspace.setExportSize(size);
            });
            // Put the cursor in the box, so the user can start typing straight away.
            GuiGlobals.getInstance().requestFocus(field);
        });
    }
}
