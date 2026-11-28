package com.kitastudio.ui;

import java.awt.Color;
import java.awt.Font;

/** Swing colours and fonts matching {@link StudioStyle}, so the launcher looks like the studio. */
final class LaunchStyle {

    static final Font REGULAR = FontFactory.loadTrueType("/Fonts/Inter-Regular.ttf");
    static final Font MEDIUM = FontFactory.loadTrueType("/Fonts/Inter-Medium.ttf");

    private LaunchStyle() {
    }

    static Color canvas() {
        return new Color(AppTheme.current().canvas);
    }

    static Color card() {
        return new Color(AppTheme.current().surface);
    }

    static Color ink() {
        return new Color(AppTheme.current().ink);
    }

    static Color muted() {
        return new Color(AppTheme.current().muted);
    }

    static Color soft() {
        return new Color(AppTheme.current().soft);
    }

    static Color accent() {
        return new Color(AppTheme.current().accent);
    }

    static Color accentTint() {
        return new Color(AppTheme.current().accentTint);
    }

    static Color track() {
        return new Color(AppTheme.current().track);
    }

    static Color primaryHover() {
        return new Color(AppTheme.current().primaryHover);
    }

    static Font regular(float size) {
        return REGULAR.deriveFont(size);
    }

    static Font medium(float size) {
        return MEDIUM.deriveFont(size);
    }
}
