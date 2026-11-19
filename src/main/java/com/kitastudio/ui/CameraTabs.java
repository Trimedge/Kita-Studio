package com.kitastudio.ui;

import com.kitastudio.camera.SavedView;
import com.simsilica.lemur.Axis;
import com.simsilica.lemur.Button;
import com.simsilica.lemur.Container;
import com.simsilica.lemur.FillMode;
import com.simsilica.lemur.GuiGlobals;
import com.simsilica.lemur.Insets3f;
import com.simsilica.lemur.TextField;
import com.simsilica.lemur.component.SpringGridLayout;
import java.util.List;

/**
 * The strip of camera tabs above the 3D view: Main, one tab per saved view, and + for a new camera. Each tab is its
 * own camera; Workspace keeps the open one up to date (see Workspace.showCamera).
 */
final class CameraTabs {

    /** How tall the strip is, in pixels; the 3D view starts under it. */
    static final float HEIGHT = 40f;
    // The widest a tab gets; with many cameras they share the strip and long names end in "…".
    private static final float MAX_TAB_WIDTH = 160f;
    // Room kept for the + button.
    private static final float ADD_WIDTH = 48f;

    private final Workspace workspace;
    private final Container strip =
            new Container(new SpringGridLayout(Axis.X, Axis.Y, FillMode.Last, FillMode.Even), StudioStyle.STATUS_BAR);
    private float width;

    CameraTabs(Workspace workspace) {
        this.workspace = workspace;
    }

    Container panel() {
        return strip;
    }

    /** Rebuilds the tabs for the strip's width, marking the open camera; call after cameras change. */
    void show(float stripWidth) {
        width = stripWidth;
        strip.clearChildren();
        List<SavedView> views = workspace.views.getAll();
        SavedView open = workspace.openCamera();
        float tabWidth = Math.min(MAX_TAB_WIDTH, (width - ADD_WIDTH) / (views.size() + 1));
        addTab(null, "Main", open == null, tabWidth);
        for (SavedView view : views) {
            addTab(view, view.getName(), view == open, tabWidth);
        }
        Button add = strip.addChild(Widgets.iconButton(Icon.PLUS));
        add.addClickCommands(source -> workspace.newCamera());
        // Takes the spare width, so the tabs stay on the left.
        strip.addChild(new Container());
    }

    /** Rebuilds at the last width, for example after a camera is added or removed. */
    void refresh() {
        if (width > 0) {
            show(width);
        }
    }

    // A tab for {@code view} (null for Main). The open one is purple; a saved view's open tab renames it when its
    // name is clicked, and has a cross inside the tab, after the name, to remove it.
    private void addTab(SavedView view, String name, boolean open, float tabWidth) {
        boolean removable = open && view != null;
        if (!removable) {
            Button tab = strip.addChild(Widgets.button(Icon.CAMERA, name,
                    open ? StudioStyle.CHOSEN : StudioStyle.CHOICE));
            tab.addClickCommands(source -> workspace.showCamera(view));
            Widgets.shorten(tab, tabWidth);
            return;
        }
        // One purple card holding the name and the cross: the card's background, the parts' own taken away.
        Container card = strip.addChild(new Container(
                new SpringGridLayout(Axis.X, Axis.Y, FillMode.First, FillMode.Even), StudioStyle.CHOSEN));
        Button tab = card.addChild(Widgets.button(Icon.CAMERA, name, StudioStyle.CHOSEN));
        tab.addClickCommands(source -> askName());
        tab.setBackground(null);
        // The card already pads like a tab; the parts' own insets would squeeze the name below the middle.
        tab.setInsets(new Insets3f(0, 0, 0, 0));
        Button remove = card.addChild(Widgets.iconButton(Icon.CLOSE));
        remove.setBackground(null);
        remove.setInsets(new Insets3f(0, 0, 0, 0));
        // The open camera is read on click: saving syncs it into a new SavedView without rebuilding the tabs.
        remove.addClickCommands(source -> workspace.removeOpenCamera());
        Widgets.shorten(tab, tabWidth - remove.getPreferredSize().x);
    }

    // The name is typed in a popup window, because keys typed into the strip would also move the camera.
    private void askName() {
        SavedView view = workspace.openCamera();
        if (view == null) {
            return;
        }
        Widgets.showDialog("Rename camera", 320f, dialog -> {
            Widgets.hint(dialog, "Name");
            TextField name = dialog.addChild(new TextField(view.getName()));
            Container buttons = dialog.addChild(Widgets.evenRow());
            buttons.setInsets(new Insets3f(14, 0, 0, 0));
            Button cancel = buttons.addChild(Widgets.button(Icon.CLOSE, "Cancel", StudioStyle.CHOICE));
            cancel.addClickCommands(source -> GuiGlobals.getInstance().getPopupState().closePopup(dialog));
            Button rename = buttons.addChild(Widgets.button(Icon.CHECK, "Rename", StudioStyle.PRIMARY));
            rename.addClickCommands(source -> {
                GuiGlobals.getInstance().getPopupState().closePopup(dialog);
                workspace.renameOpenCamera(name.getText());
            });
            GuiGlobals.getInstance().requestFocus(name);
        });
    }
}
