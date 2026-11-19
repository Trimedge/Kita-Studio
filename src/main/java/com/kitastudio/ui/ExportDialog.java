package com.kitastudio.ui;

import com.jme3.math.Vector3f;
import com.kitastudio.io.PictureFormat;
import com.simsilica.lemur.Button;
import com.simsilica.lemur.Container;
import com.simsilica.lemur.GuiGlobals;
import com.simsilica.lemur.Insets3f;
import com.simsilica.lemur.Label;
import com.simsilica.lemur.TextField;
import com.simsilica.lemur.Axis;
import com.simsilica.lemur.FillMode;
import com.simsilica.lemur.component.SpringGridLayout;
import com.simsilica.lemur.event.PopupState;

/** The Export window; its choices last until the studio closes and are not part of the scene. */
final class ExportDialog {

    // Longest side in pixels; 0 means the view's size on screen.
    static final int[] SIZES = {0, 1920, 2560, 3840};
    static final int MIN_CUSTOM_SIZE = 256;
    static final int MAX_SIZE = 3840;

    private static final String[] SIZE_NAMES = {"View", "HD", "2K", "4K", "Custom"};
    private static final int CUSTOM = SIZES.length;
    private static final String[] FORMAT_NAMES = {"PNG", "JPG"};
    private static final String[] DETAIL_NAMES = {"Leave out", "Include"};
    private static final float DEFAULT_JPG_QUALITY = 90f;
    private static final String DEFAULT_CUSTOM_SIZE = "3000";
    private static final float WIDTH = 460f;
    private static final float TEXT_WIDTH = WIDTH - 44f;
    // Outer buttons drop their own 2 px edge so the footer lines up with the switches above.
    private static final float BUTTON_GAP = 3f;

    private final Workspace workspace;
    // The open window's slider, or null when JPG is not chosen; read every frame by update().
    private Scrubber jpgQuality;
    private TextField customSize;
    private Container sizeSlot;
    private Label customProblem;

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

    void open() {
        Widgets.showDialog("Export picture", WIDTH, dialog -> {
            heading(dialog, "Format", 12f);
            Container qualitySlot = new Container();
            Widgets.options(Widgets.optionsTrack(dialog), FORMAT_NAMES, workspace.exportOptions().format().ordinal(),
                    index -> {
                        workspace.setExportFormat(PictureFormat.values()[index]);
                        showQuality(qualitySlot);
                        refit(dialog);
                    });
            dialog.addChild(qualitySlot);
            showQuality(qualitySlot);

            heading(dialog, "Size", 14f);
            Container sizeSlot = new Container();
            Widgets.options(Widgets.optionsTrack(dialog), SIZE_NAMES, indexOfSize(workspace.exportSize()), index -> {
                if (index < CUSTOM) {
                    workspace.setExportSize(SIZES[index]);
                }
                showSize(sizeSlot, index);
                refit(dialog);
            });
            dialog.addChild(sizeSlot);
            showSize(sizeSlot, indexOfSize(workspace.exportSize()));

            heading(dialog, "Shot details", 14f);
            Widgets.options(Widgets.optionsTrack(dialog), DETAIL_NAMES, workspace.isShotDetailsOn() ? 1 : 0,
                    index -> workspace.setShotDetails(index == 1));
            hint(dialog, "Lens, exposure and lights, stored inside the file as text.");

            Container footer = dialog.addChild(new Container(
                    new SpringGridLayout(Axis.X, Axis.Y, FillMode.Last, FillMode.Even)));
            footer.setInsets(new Insets3f(22, 0, 0, 0));
            Button copy = footer.addChild(Widgets.button(Icon.COPY, "Copy", StudioStyle.CHOICE));
            copy.setInsets(new Insets3f(0, 0, 0, BUTTON_GAP));
            copy.addClickCommands(source -> run(dialog, workspace::copyPicture));
            Button views = footer.addChild(Widgets.button(Icon.CAMERA,
                    "Saved views (" + workspace.views.getAll().size() + ")", StudioStyle.CHOICE));
            views.setInsets(new Insets3f(0, BUTTON_GAP, 0, BUTTON_GAP));
            views.addClickCommands(source -> run(dialog, workspace::exportSavedViews));
            Button export = footer.addChild(Widgets.button(Icon.DOWNLOAD, "Export", StudioStyle.PRIMARY));
            export.setInsets(new Insets3f(0, BUTTON_GAP, 0, 0));
            export.addClickCommands(source -> run(dialog, workspace::exportToFile));
        });
    }

    /** Call every frame. Not undo history: export options are not scene edits. */
    void update() {
        if (jpgQuality != null && jpgQuality.changed()) {
            workspace.setJpgQuality(jpgQuality.value() / 100f);
        }
    }

    private void showQuality(Container slot) {
        slot.clearChildren();
        jpgQuality = null;
        if (workspace.exportOptions().format() == PictureFormat.JPG) {
            jpgQuality = new Scrubber(slot, "JPG quality", "%.0f%%", 50, 100, DEFAULT_JPG_QUALITY, 5);
            jpgQuality.show(Math.round(workspace.exportOptions().jpgQuality() * 100));
        }
    }

    private void showSize(Container slot, int index) {
        slot.clearChildren();
        sizeSlot = slot;
        customSize = null;
        customProblem = null;
        if (index == 0) {
            hint(slot, "As big as the picture on screen, inside the crop.");
        } else if (index < CUSTOM) {
            hint(slot, SIZES[index] + " px on the long side; the short side follows the crop shape.");
        } else {
            int current = workspace.exportSize();
            Container row = slot.addChild(Widgets.row());
            customSize = row.addChild(new TextField(indexOfSize(current) == CUSTOM
                    ? Integer.toString(current) : DEFAULT_CUSTOM_SIZE));
            Label unit = row.addChild(new Label("px on the long side", StudioStyle.HINT));
            unit.setInsets(new Insets3f(0, 10, 8, 0));
            hint(slot, "From " + MIN_CUSTOM_SIZE + " to " + MAX_SIZE + " px; the short side follows the crop shape.");
            GuiGlobals.getInstance().requestFocus(customSize);
        }
    }

    private void run(Container dialog, Runnable action) {
        if (customSize != null) {
            int size;
            try {
                size = Integer.parseInt(customSize.getText().strip());
            } catch (NumberFormatException e) {
                size = -1;
            }
            if (size < MIN_CUSTOM_SIZE || size > MAX_SIZE) {
                if (customProblem == null) {
                    customProblem = hint(sizeSlot, "");
                    customProblem.setColor(StudioStyle.INK);
                }
                customProblem.setText("Type a whole number from " + MIN_CUSTOM_SIZE + " to " + MAX_SIZE + ".");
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

    private static void heading(Container parent, String text, float above) {
        Label label = parent.addChild(new Label(text, StudioStyle.CARD_TITLE));
        label.setInsets(new Insets3f(above, 0, 6, 0));
    }

    private static Label hint(Container parent, String text) {
        Label label = parent.addChild(new Label(text, StudioStyle.HINT));
        label.setMaxWidth(TEXT_WIDTH);
        return label;
    }
}
