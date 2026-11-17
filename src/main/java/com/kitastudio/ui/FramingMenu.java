package com.kitastudio.ui;

import com.jme3.math.ColorRGBA;
import com.jme3.math.Vector3f;
import com.kitastudio.camera.AspectRatio;
import com.simsilica.lemur.Button;
import com.simsilica.lemur.Container;
import com.simsilica.lemur.GuiGlobals;
import com.simsilica.lemur.Insets3f;
import com.simsilica.lemur.Label;
import com.simsilica.lemur.TextField;
import com.simsilica.lemur.event.PopupState;

/**
 * The crop shape button's menu in the top bar: every ready-made shape, and a window to type a shape
 * of your own (width and height).
 */
final class FramingMenu {

    private static final float DIALOG_WIDTH = 360f;
    private static final float TEXT_WIDTH = DIALOG_WIDTH - 44f;
    // An invisible check on unchosen items keeps every item's text lined up.
    private static final ColorRGBA HIDDEN = new ColorRGBA(0f, 0f, 0f, 0f);

    private final Workspace workspace;

    FramingMenu(Workspace workspace) {
        this.workspace = workspace;
    }

    private static PopupState popups() {
        return GuiGlobals.getInstance().getPopupState();
    }

    /** Opens the menu just below {@code anchor} (the shape button); a click anywhere else closes it. */
    void open(Button anchor) {
        AspectRatio current = workspace.aspect();
        Container menu = new Container(StudioStyle.MENU);
        for (AspectRatio preset : AspectRatio.PRESETS) {
            String text = preset.isFree() ? preset.getLabel()
                    : preset.getDisplayName() + "  \u00B7  " + preset.getLabel();
            addItem(menu, text, preset == current, () -> workspace.setAspect(preset));
        }
        String custom = current.isCustom() ? "Custom: " + current.getDisplayName() + "\u2026" : "Custom\u2026";
        addItem(menu, custom, current.isCustom(), this::showCustom);

        // Line the menu's left edge up with the button's, just under it.
        Vector3f corner = anchor.getWorldTranslation();
        menu.setLocalTranslation(corner.x, corner.y - anchor.getSize().y - 6f, 0f);
        popups().showPopup(menu);
    }

    private void addItem(Container menu, String text, boolean chosen, Runnable action) {
        Button item = menu.addChild(new Button(text, StudioStyle.MENU_ITEM));
        item.setIcon(Icons.component(Icon.CHECK, chosen ? StudioStyle.ACCENT : HIDDEN));
        item.addClickCommands(source -> {
            popups().closePopup(menu);
            action.run();
        });
    }

    private void showCustom() {
        AspectRatio current = workspace.aspect();
        String startWidth = current.isFree() ? "3" : AspectRatio.format(current.getWidth());
        String startHeight = current.isFree() ? "2" : AspectRatio.format(current.getHeight());

        Widgets.showDialog("Custom crop shape", DIALOG_WIDTH, dialog -> {
            Label hint = dialog.addChild(new Label(
                    "Type the picture's width and height in any units, such as 7 and 5, or 2.39 and 1.",
                    StudioStyle.HINT));
            hint.setMaxWidth(TEXT_WIDTH);

            Container sides = dialog.addChild(Widgets.evenRow());
            sides.setInsets(new Insets3f(10, 0, 0, 0));
            TextField widthField = side(sides, "Width", startWidth);
            TextField heightField = side(sides, "Height", startHeight);
            Label status = dialog.addChild(new Label("", StudioStyle.HINT));
            status.setMaxWidth(TEXT_WIDTH);

            Container buttons = dialog.addChild(Widgets.evenRow());
            buttons.setInsets(new Insets3f(14, 0, 0, 0));
            Button cancel = buttons.addChild(Widgets.button(Icon.CLOSE, "Cancel", StudioStyle.CHOICE));
            cancel.addClickCommands(source -> popups().closePopup(dialog));
            Button use = buttons.addChild(Widgets.button(Icon.CHECK, "Use shape", StudioStyle.PRIMARY));
            use.addClickCommands(source -> {
                float width;
                float height;
                try {
                    width = number(widthField);
                    height = number(heightField);
                } catch (NumberFormatException e) {
                    status.setText("Type a number in both boxes, such as 7 and 5.");
                    return;
                }
                String problem = AspectRatio.checkCustom(width, height);
                if (problem != null) {
                    status.setText(problem);
                    return;
                }
                popups().closePopup(dialog);
                workspace.setAspect(AspectRatio.custom(width, height));
            });
            // Put the cursor in the first box, so the user can start typing straight away.
            GuiGlobals.getInstance().requestFocus(widthField);
        });
    }

    private static TextField side(Container row, String name, String start) {
        Container column = row.addChild(new Container());
        column.addChild(new Label(name, StudioStyle.HINT));
        return column.addChild(new TextField(start));
    }

    // Accepts a comma as the decimal mark too, as many countries write 2,39.
    private static float number(TextField field) {
        return Float.parseFloat(field.getText().strip().replace(',', '.'));
    }
}
