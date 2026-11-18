package com.kitastudio.ui;

import com.jme3.math.ColorRGBA;
import com.jme3.math.Vector3f;
import com.kitastudio.camera.CompositionGuide;
import com.simsilica.lemur.Button;
import com.simsilica.lemur.Container;
import com.simsilica.lemur.GuiGlobals;
import com.simsilica.lemur.event.PopupState;

/** The Guides button's menu in the top bar: no guide, every composition guide, and turning the chosen one. */
final class GuideMenu {

    // An invisible check on unchosen items keeps every item's text lined up.
    private static final ColorRGBA HIDDEN = new ColorRGBA(0f, 0f, 0f, 0f);

    private final Workspace workspace;

    GuideMenu(Workspace workspace) {
        this.workspace = workspace;
    }

    private static PopupState popups() {
        return GuiGlobals.getInstance().getPopupState();
    }

    /** Opens the menu just below {@code anchor} (the Guides button); a click anywhere else closes it. */
    void open(Button anchor) {
        CompositionGuide current = workspace.guide();
        Container menu = new Container(StudioStyle.MENU);
        addItem(menu, "No guide", current == null, () -> workspace.setGuide(null));
        for (CompositionGuide guide : CompositionGuide.values()) {
            addItem(menu, guide.getDisplayName(), guide == current, () -> workspace.setGuide(guide));
        }
        if (current != null && current.isTurnable()) {
            Button turn = menu.addChild(new Button("Turn to the next corner", StudioStyle.MENU_ITEM));
            turn.setIcon(Icons.component(Icon.RESET, StudioStyle.MUTED));
            turn.addClickCommands(source -> {
                popups().closePopup(menu);
                workspace.turnGuide();
            });
        }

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
}
