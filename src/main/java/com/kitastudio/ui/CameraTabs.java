package com.kitastudio.ui;

import com.kitastudio.camera.SavedView;
import com.simsilica.lemur.Axis;
import com.simsilica.lemur.Button;
import com.simsilica.lemur.Container;
import com.simsilica.lemur.FillMode;
import com.simsilica.lemur.GuiGlobals;
import com.simsilica.lemur.Insets3f;
import com.simsilica.lemur.Label;
import com.simsilica.lemur.TextField;
import com.simsilica.lemur.component.SpringGridLayout;
import java.util.List;

/** The strip of camera tabs above the 3D view: Main, one tab per saved view, and + for a new camera. */
final class CameraTabs {

    /** How tall the strip is, in pixels; the 3D view starts under it. */
    static final float HEIGHT = 40f;
    // Long names end in "…".
    private static final float MAX_TAB_WIDTH = 160f;
    private static final float ADD_WIDTH = 48f;
    private static final float DIALOG_WIDTH = 340f;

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
        strip.addChild(new Container());
    }

    /** Rebuilds at the last width, for example after a camera is added or removed. */
    void refresh() {
        if (width > 0) {
            show(width);
        }
    }

    // The open saved-view tab renames on a name click and removes with its cross.
    private void addTab(SavedView view, String name, boolean open, float tabWidth) {
        boolean removable = open && view != null;
        if (!removable) {
            Button tab = strip.addChild(Widgets.button(tabIcon(view), name,
                    open ? StudioStyle.CHOSEN : StudioStyle.CHOICE));
            tab.addClickCommands(source -> workspace.showCamera(view));
            Widgets.shorten(tab, tabWidth);
            return;
        }
        Container card = strip.addChild(new Container(
                new SpringGridLayout(Axis.X, Axis.Y, FillMode.First, FillMode.Even), StudioStyle.CHOSEN));
        Button tab = card.addChild(Widgets.button(tabIcon(view), name, StudioStyle.CHOSEN));
        tab.addClickCommands(source -> askName());
        tab.setBackground(null);
        // The card already pads; the parts' insets would push the name off centre.
        tab.setInsets(new Insets3f(0, 0, 0, 0));
        Button remove = card.addChild(Widgets.iconButton(Icon.CLOSE));
        remove.setBackground(null);
        remove.setInsets(new Insets3f(0, 0, 0, 0));
        // Read on click: saving replaces the open view without rebuilding the tabs.
        remove.addClickCommands(source -> workspace.removeOpenCamera());
        Widgets.shorten(tab, tabWidth - remove.getPreferredSize().x);
    }

    // A lightbulb marks views with their own lights.
    private static Icon tabIcon(SavedView view) {
        return view != null && view.getLights() != null ? Icon.LIGHTBULB : Icon.CAMERA;
    }

    private void askName() {
        SavedView view = workspace.openCamera();
        if (view == null) {
            return;
        }
        Widgets.showDialog("Rename camera", DIALOG_WIDTH, dialog -> {
            dialog.addChild(new Label("Name", StudioStyle.HINT));
            TextField name = dialog.addChild(new TextField(view.getName()));
            Button cancel = Widgets.button(Icon.CLOSE, "Cancel", StudioStyle.CHOICE);
            cancel.addClickCommands(source -> GuiGlobals.getInstance().getPopupState().closePopup(dialog));
            Button rename = Widgets.button(Icon.CHECK, "Rename", StudioStyle.PRIMARY);
            Widgets.buttonRow(dialog, DIALOG_WIDTH, cancel, rename);
            rename.addClickCommands(source -> {
                GuiGlobals.getInstance().getPopupState().closePopup(dialog);
                workspace.renameOpenCamera(name.getText());
            });
            GuiGlobals.getInstance().requestFocus(name);
        });
    }
}
