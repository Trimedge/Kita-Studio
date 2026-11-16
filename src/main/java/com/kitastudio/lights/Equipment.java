package com.kitastudio.lights;

/**
 * The kinds of light the user can put in the studio, named as a photographer would.
 * Each one knows its display name and how bright it is at 0 stops.
 */
public enum Equipment {
    // Big and diffused: wide cone with a soft edge and soft shadows.
    SOFTBOX("Softbox", 2.5f),
    // Narrow, hard-edged beam with crisp shadows.
    SPOTLIGHT("Spotlight", 3f),
    // A bulb with no modifier: light spreads in every direction and gives hard shadows.
    BARE_BULB("Bare bulb", 2f),
    // Very far away, so its rays are parallel and its position only sets the angle.
    SUN("Sun", 1.2f);

    private final String displayName;
    private final float baseIntensity;

    Equipment(String displayName, float baseIntensity) {
        this.displayName = displayName;
        this.baseIntensity = baseIntensity;
    }

    public String getDisplayName() {
        return displayName;
    }

    /** Engine brightness at 0 stops; each stop doubles or halves it. */
    float getBaseIntensity() {
        return baseIntensity;
    }
}
