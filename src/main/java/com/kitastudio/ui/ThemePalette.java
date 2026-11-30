package com.kitastudio.ui;

import com.kitastudio.io.LookLibrary;

/** Six colours the user picks, plus the four the program derives. Built-ins keep their own derived colours. */
public final class ThemePalette {

    private static final double DARK_BELOW = 0.4;

    public final String name;
    /** {@code light}, {@code dark}, {@code black}, or the saved file's stem. */
    public final String id;
    public final int canvas;
    public final int surface;
    public final int ink;
    public final int muted;
    public final int soft;
    public final int accent;
    public final int track;
    /** Fill of the chosen segment on its track. */
    public final int raised;
    public final int accentTint;
    public final int accentFill;
    public final int primaryHover;
    /** Text colour of the primary button while hovered (Lemur). {@code primaryHover} is its hover fill (Swing). */
    public final int primaryHoverText;

    private ThemePalette(String name, String id, int canvas, int surface, int ink, int muted, int soft, int accent,
                         int track, int raised, int accentTint, int accentFill, int primaryHover,
                         int primaryHoverText) {
        this.name = name;
        this.id = id;
        this.canvas = canvas;
        this.surface = surface;
        this.ink = ink;
        this.muted = muted;
        this.soft = soft;
        this.accent = accent;
        this.track = track;
        this.raised = raised;
        this.accentTint = accentTint;
        this.accentFill = accentFill;
        this.primaryHoverText = primaryHoverText;
        this.primaryHover = primaryHover;
    }

    public static ThemePalette light() {
        return new ThemePalette("Light", "light", 0xF2F2F2, 0xFFFFFF, 0x141414, 0x7A7A7A, 0xEEEEEE, 0xB154F9,
                0xE4E4E4, 0xFFFFFF, 0xF4E9FE, 0xD7B0FB, 0x2A2A2A, 0xD9B3FC);
    }

    public static ThemePalette dark() {
        return derived("Dark", "dark", 0x1C1C1E, 0x2C2C2E, 0xF2F2F2, 0x9A9AA0, 0x3A3A3C, 0xC77DFA);
    }

    public static ThemePalette black() {
        return derived("Black", "black", 0x000000, 0x101010, 0xF5F5F5, 0x8E8E93, 0x1A1A1A, 0xC77DFA);
    }

    /** {@code null} when {@code id} is not one of the three built-ins. */
    public static ThemePalette builtin(String id) {
        if (id == null) {
            return null;
        }
        return switch (id) {
            case "light" -> light();
            case "dark" -> dark();
            case "black" -> black();
            default -> null;
        };
    }

    /** The last four colours are derived. The id is the file stem {@link LookLibrary#safeStem} would use. */
    public static ThemePalette custom(String name, int canvas, int surface, int ink, int muted, int soft, int accent) {
        return derived(name, LookLibrary.safeStem(name, "_theme"), canvas, surface, ink, muted, soft, accent);
    }

    /** Same colours, with the stem of the file that actually holds them. */
    public ThemePalette withId(String id) {
        return new ThemePalette(name, id, canvas, surface, ink, muted, soft, accent, track, raised, accentTint,
                accentFill, primaryHover, primaryHoverText);
    }

    /** Dark themes get dark window chrome and a track that sinks into the canvas. */
    public boolean isDark() {
        return relativeLuminance(canvas) < DARK_BELOW;
    }

    /** sRGB relative luminance, 0–1. Dark window chrome is used below {@link #DARK_BELOW}. */
    public static double relativeLuminance(int hex) {
        double red = linear(((hex >> 16) & 0xFF) / 255.0);
        double green = linear(((hex >> 8) & 0xFF) / 255.0);
        double blue = linear((hex & 0xFF) / 255.0);
        return 0.2126 * red + 0.7152 * green + 0.0722 * blue;
    }

    public static String hex(int colour) {
        return String.format("#%06X", colour & 0xFFFFFF);
    }

    private static ThemePalette derived(String name, String id, int canvas, int surface, int ink, int muted, int soft,
                                        int accent) {
        boolean dark = relativeLuminance(canvas) < DARK_BELOW;
        // On dark themes the track sinks into the canvas and the chosen segment is lifted off it.
        return new ThemePalette(name, id, canvas, surface, ink, muted, soft, accent,
                dark ? canvas : mix(soft, ink, 8), dark ? soft : surface, mix(surface, accent, 14),
                mix(surface, accent, 62), mix(ink, surface, 18), mix(surface, accent, 45));
    }

    /** Each channel is {@code (a * (100 - percentOfB) + b * percentOfB) / 100}. */
    static int mix(int a, int b, int percentOfB) {
        int keep = 100 - percentOfB;
        int red = (((a >> 16) & 0xFF) * keep + ((b >> 16) & 0xFF) * percentOfB) / 100;
        int green = (((a >> 8) & 0xFF) * keep + ((b >> 8) & 0xFF) * percentOfB) / 100;
        int blue = ((a & 0xFF) * keep + (b & 0xFF) * percentOfB) / 100;
        return (red << 16) | (green << 8) | blue;
    }

    private static double linear(double channel) {
        return channel <= 0.04045 ? channel / 12.92 : Math.pow((channel + 0.055) / 1.055, 2.4);
    }
}
