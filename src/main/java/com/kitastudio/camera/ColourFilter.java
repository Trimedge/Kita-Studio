package com.kitastudio.camera;

import com.jme3.math.ColorRGBA;

/**
 * Coloured filters, like the glass filters photographers screw onto a lens or the gels they put over
 * lights. The numbers are the classic Wratten filter names (81A, 80A, 25...) photographers still use.
 *
 * A filter lets its own colour through and holds back the rest. A real filter also darkens the picture;
 * here the picture is brightened back, so a filter only changes the colour, not the exposure.
 */
public enum ColourFilter {
    WARM("Warm 81A", "Amber: golden-hour warmth, warmer skin", 1.00f, 0.84f, 0.66f),
    COOL("Cool 80A", "Blue: cold, moonlit or clinical", 0.66f, 0.80f, 1.00f),
    RED("Red 25", "Strong red: dramatic, darkens blue skies", 1.00f, 0.36f, 0.30f),
    ORANGE("Orange 21", "Orange: sunset and candlelight", 1.00f, 0.62f, 0.32f),
    YELLOW("Yellow 8", "Pale yellow: a sunny, faded look", 1.00f, 0.95f, 0.50f),
    GREEN("Green 11", "Green: fresh foliage, or eerie", 0.58f, 1.00f, 0.58f),
    MAGENTA("Magenta", "Pink-purple: dreamy, neon nights", 1.00f, 0.58f, 0.95f),
    TEAL("Teal", "Blue-green: the film look in shadows", 0.45f, 0.90f, 0.95f),
    /** The user's own colour, picked on a colour wheel; each layer keeps its own (see EffectLayer). */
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

    /** The filter's colour (white for CUSTOM, whose colour belongs to each layer). Do not change it. */
    public ColorRGBA getColour() {
        return colour;
    }
}
