package com.kitastudio.ui;

import com.formdev.flatlaf.FlatDarkLaf;
import com.formdev.flatlaf.FlatLaf;
import com.formdev.flatlaf.FlatLightLaf;
import java.util.Map;
import javax.swing.UIManager;

/** FlatLaf look for the Swing windows (launcher, file dialogs), following the active theme. */
final class SwingLook {

    private SwingLook() {
    }

    /** Safe to call again after the theme changes. Call it on Swing's thread before a window is made. */
    static void apply() {
        String accent = String.format("#%06X", AppTheme.current().accent);
        FlatLaf.setGlobalExtraDefaults(Map.of("@accentColor", accent));
        if (ThemePalette.relativeLuminance(AppTheme.current().canvas) < 0.4) {
            FlatDarkLaf.setup();
        } else {
            FlatLightLaf.setup();
        }

        UIManager.put("defaultFont", LaunchStyle.regular(13f));
        UIManager.put("Component.arc", 10);
        UIManager.put("Button.arc", 10);
        UIManager.put("TextComponent.arc", 8);
        UIManager.put("Component.focusWidth", 1);
        UIManager.put("ScrollBar.thumbArc", 999);
        UIManager.put("ScrollBar.thumbInsets", new java.awt.Insets(2, 2, 2, 2));
        UIManager.put("ScrollBar.width", 10);
        UIManager.put("ScrollBar.showButtons", false);
        FlatLaf.updateUI();
    }
}
