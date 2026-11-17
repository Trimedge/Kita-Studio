package com.kitastudio.ui;

import com.formdev.flatlaf.FlatLaf;
import com.formdev.flatlaf.FlatLightLaf;
import java.util.Map;
import javax.swing.UIManager;

/**
 * The look of Kita Studio's Swing windows (the launch window and the open and save dialogs).
 * Swing's own look is dated, so FlatLaf (a free, modern look for Swing) draws them instead: light,
 * flat and rounded, with the studio's purple and the Inter font, so they match the rest of the program.
 */
final class SwingLook {

    private static boolean installed;

    private SwingLook() {
    }

    /** Sets the look up once; call it on Swing's thread before the first window is made. */
    static synchronized void install() {
        if (installed) {
            return;
        }
        installed = true;
        // FlatLaf colours many details (selection, focus rings, checkboxes) from one accent colour.
        FlatLaf.setGlobalExtraDefaults(Map.of("@accentColor", "#B154F9"));
        FlatLightLaf.setup();

        UIManager.put("defaultFont", LaunchStyle.regular(13f));
        // Rounded corners, like the studio's buttons and cards.
        UIManager.put("Component.arc", 10);
        UIManager.put("Button.arc", 10);
        UIManager.put("TextComponent.arc", 8);
        UIManager.put("Component.focusWidth", 1);
        // Thin rounded scroll bars without arrow buttons.
        UIManager.put("ScrollBar.thumbArc", 999);
        UIManager.put("ScrollBar.thumbInsets", new java.awt.Insets(2, 2, 2, 2));
        UIManager.put("ScrollBar.width", 10);
        UIManager.put("ScrollBar.showButtons", false);
    }
}
