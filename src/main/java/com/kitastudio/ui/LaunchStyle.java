package com.kitastudio.ui;

import java.awt.Color;
import java.awt.Font;

/**
 * Colours and fonts for the Swing launch window. They match the in-studio sidebar ({@link StudioStyle}),
 * so the program looks the same before and after the studio opens.
 */
final class LaunchStyle {

    static final Color CANVAS = new Color(0xF2F2F2);
    static final Color CARD = Color.WHITE;
    static final Color INK = new Color(0x141414);
    static final Color MUTED = new Color(0x7A7A7A);
    static final Color SOFT = new Color(0xEEEEEE);
    static final Color ACCENT = new Color(0xB154F9);
    static final Color ACCENT_TINT = new Color(0xF4E9FE);

    static final Font REGULAR = FontFactory.loadTrueType("/Fonts/Inter-Regular.ttf");
    static final Font MEDIUM = FontFactory.loadTrueType("/Fonts/Inter-Medium.ttf");

    private LaunchStyle() {
    }

    static Font regular(float size) {
        return REGULAR.deriveFont(size);
    }

    static Font medium(float size) {
        return MEDIUM.deriveFont(size);
    }
}
