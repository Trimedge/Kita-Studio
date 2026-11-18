package com.kitastudio.ui;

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
 * The window the Export button opens: format, JPG quality, size and shot details, then export to a file,
 * copy to the clipboard or export every saved view. The choices last until the studio closes; they are not
 * part of the scene.
 */
final class ExportDialog {

    // Export sizes: the longest side in pixels, or 0 for "the size of the view on screen".
    static final int[] SIZES = {0, 1920, 2560, 3840};
    static final int MIN_CUSTOM_SIZE = 256;
    // The spec's "up to 4K".
    static final int MAX_SIZE = 3840;

    private static final String[] SIZE_NAMES = {"View", "HD", "2K", "4K", "Custom"};
    private static final int CUSTOM = SIZES.length;
    private static final String[] FORMAT_NAMES = {"PNG", "JPG"};
    private static final String[] DETAIL_NAMES = {"Leave out", "Include"};
    private static final float DEFAULT_JPG_QUALITY = 90f;
    private static final String DEFAULT_CUSTOM_SIZE = "3000";
    private static final float WIDTH = 420f;
    private static final float TEXT_WIDTH = WIDTH - 44f;

    private final Workspace workspace;
    // The open window's slider, or null when JPG is not chosen; read every frame by update().
    private Scrubber jpgQuality;
    // The custom size box, or null when a ready-made size is chosen.
    private TextField customSize;

    ExportDialog(Workspace workspace) {
        this.workspace = workspace;
    }

    private static PopupState popups() {
        return GuiGlobals.getInstance().getPopupState();
    }

    private static int indexOfSize(int size) {
        for (int i = 0; i < SIZES.length; i++) {
            if (SIZES[i] == size) {
                return i;
            }
        }
        return CUSTOM;
    }

    /** Opens the export window in the middle of the screen; the studio behind is dimmed until it closes. */
    void open() {
        Widgets.showDialog("Export picture", WIDTH, dialog -> {
            heading(dialog, "Format");
            Container qualitySlot = new Container();
            Widgets.options(Widgets.optionsTrack(dialog), FORMAT_NAMES, workspace.exportOptions().format().ordinal(),
                    index -> {
                        workspace.setExportFormat(PictureFormat.values()[index]);
                        showQuality(qualitySlot);
                        refit(dialog);
                    });
            dialog.addChild(qualitySlot);
            showQuality(qualitySlot);

            heading(dialog, "Size");
            Container customSlot = new Container();
            Widgets.options(Widgets.optionsTrack(dialog), SIZE_NAMES, indexOfSize(workspace.exportSize()), index -> {
                if (index < CUSTOM) {
                    workspace.setExportSize(SIZES[index]);
                }
                showCustomSize(customSlot, index == CUSTOM);
                refit(dialog);
            });
            dialog.addChild(customSlot);
            showCustomSize(customSlot, indexOfSize(workspace.exportSize()) == CUSTOM);
            hint(dialog, "The short side follows the crop shape. View is the size of the picture on screen.");

            heading(dialog, "Shot details");
            Widgets.options(Widgets.optionsTrack(dialog), DETAIL_NAMES, workspace.isShotDetailsOn() ? 1 : 0,
                    index -> workspace.setShotDetails(index == 1));
            hint(dialog, "Lens, exposure and lights, stored inside the file as text.");

            Label status = hint(dialog, "");

            Container others = dialog.addChild(Widgets.evenRow());
            others.setInsets(new Insets3f(14, 0, 0, 0));
            Button copy = others.addChild(Widgets.button(Icon.COPY, "Copy to clipboard", StudioStyle.CHOICE));
            copy.addClickCommands(source -> run(dialog, status, workspace::copyPicture));
            Button views = others.addChild(Widgets.button(Icon.CAMERA,
                    "All saved views (" + workspace.views.getAll().size() + ")\u2026", StudioStyle.CHOICE));
            views.addClickCommands(source -> run(dialog, status, workspace::exportSavedViews));

            Container buttons = dialog.addChild(Widgets.evenRow());
            buttons.setInsets(new Insets3f(8, 0, 0, 0));
            Button cancel = buttons.addChild(Widgets.button(Icon.CLOSE, "Cancel", StudioStyle.CHOICE));
            cancel.addClickCommands(source -> popups().closePopup(dialog));
            Button export = buttons.addChild(Widgets.button(Icon.DOWNLOAD, "Export\u2026", StudioStyle.PRIMARY));
            export.addClickCommands(source -> run(dialog, status, workspace::exportToFile));
        });
    }

    /** Passes slider changes on; call every frame. Not undo history: export options are not scene edits. */
    void update() {
        if (jpgQuality != null && jpgQuality.changed()) {
            workspace.setJpgQuality(jpgQuality.value() / 100f);
        }
    }

    // JPG quality only matters for JPG, so the slider shows only then.
    private void showQuality(Container slot) {
        slot.clearChildren();
        jpgQuality = null;
        if (workspace.exportOptions().format() == PictureFormat.JPG) {
            jpgQuality = new Scrubber(slot, "JPG quality", "%.0f%%", 50, 100, DEFAULT_JPG_QUALITY, 5);
            jpgQuality.show(Math.round(workspace.exportOptions().jpgQuality() * 100));
        }
    }

    private void showCustomSize(Container slot, boolean shown) {
        slot.clearChildren();
        customSize = null;
        if (shown) {
            int current = workspace.exportSize();
            hint(slot, "Long side in pixels, from " + MIN_CUSTOM_SIZE + " to " + MAX_SIZE);
            customSize = slot.addChild(new TextField(indexOfSize(current) == CUSTOM
                    ? Integer.toString(current) : DEFAULT_CUSTOM_SIZE));
            GuiGlobals.getInstance().requestFocus(customSize);
        }
    }

    // Takes the typed custom size (if any) first; a bad one keeps the window open with a message instead.
    private void run(Container dialog, Label status, Runnable action) {
        if (customSize != null) {
            int size;
            try {
                size = Integer.parseInt(customSize.getText().strip());
            } catch (NumberFormatException e) {
                size = -1;
            }
            if (size < MIN_CUSTOM_SIZE || size > MAX_SIZE) {
                status.setText("Type a whole number from " + MIN_CUSTOM_SIZE + " to " + MAX_SIZE + " as the size.");
                refit(dialog);
                return;
            }
            workspace.setExportSize(size);
        }
        popups().closePopup(dialog);
        action.run();
    }

    // The window was sized to its first contents; after showing or hiding a part, size and centre it again.
    private static void refit(Container dialog) {
        dialog.setPreferredSize(null);
        dialog.setPreferredSize(new Vector3f(WIDTH, dialog.getPreferredSize().y, 0));
        popups().centerInGui(dialog);
    }

    private static void heading(Container parent, String text) {
        Label label = parent.addChild(new Label(text, StudioStyle.HINT));
        label.setInsets(new Insets3f(10, 0, 2, 0));
    }

    private static Label hint(Container parent, String text) {
        Label label = parent.addChild(new Label(text, StudioStyle.HINT));
        label.setMaxWidth(TEXT_WIDTH);
        return label;
    }
}
