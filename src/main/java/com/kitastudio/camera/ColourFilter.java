package com.kitastudio.camera;

import com.jme3.math.ColorRGBA;

/** Coloured lens filters and light gels, named by their Wratten numbers. */
public enum ColourFilter {
    WARM("Warm 81A", "Amber. Adds golden-hour warmth and warmer skin", 1.00f, 0.84f, 0.66f),
    COOL("Cool 80A", "Blue. Feels cold, moonlit or clinical", 0.66f, 0.80f, 1.00f),
    RED("Red 25", "Strong red. Dramatic, and darkens blue skies", 1.00f, 0.36f, 0.30f),
    ORANGE("Orange 21", "Orange, like sunset or candlelight", 1.00f, 0.62f, 0.32f),
    YELLOW("Yellow 8", "Pale yellow for a sunny, faded look", 1.00f, 0.95f, 0.50f),
    GREEN("Green 11", "Green, for fresh leaves or an eerie mood", 0.58f, 1.00f, 0.58f),
    MAGENTA("Magenta", "Pink-purple, dreamy like neon at night", 1.00f, 0.58f, 0.95f),
    TEAL("Teal", "Blue-green, the film look in the shadows", 0.45f, 0.90f, 0.95f),
    /** Colour lives on each layer (see EffectLayer). */
    CUSTOM("Custom", "Your own colour from the colour wheel", 1.00f, 1.00f, 1.00f);

    private final String displayName;
    private final String description;
    private final ColorRGBA colour;

    ColourFilter(String displayName, String description, float red, float green, float blue) {
        this.displayName = displayName;
        this.description = description;
        this.colour = new ColorRGBA(red, green, blue, 1f);
    }

    public String getDisplayName() {
        return displayName;
    }

    public String getDescription() {
        return description;
    }

    /** White for CUSTOM. Shared instance: do not change it. */
    public ColorRGBA getColour() {
        return colour;
    }
}
