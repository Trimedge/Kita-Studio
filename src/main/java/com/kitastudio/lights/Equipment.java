package com.kitastudio.lights;

/**
 * The kinds of light the user can put in the studio, named as a photographer would.
 * Each one knows its display name, how bright it is at 0 stops, and what its size control means:
 * a softbox's size in metres, a spotlight's beam angle in degrees; bulbs and the sun have none.
 */
public enum Equipment {
    // Big and diffused: wide cone with a soft edge and soft shadows. Bigger softboxes spread wider.
    SOFTBOX("Softbox", 2.5f, "Size", "%.1f m", 0.3f, 2f, 1f, 0.1f),
    // Narrow, hard-edged beam with crisp shadows.
    SPOTLIGHT("Spotlight", 3f, "Beam", "%.0f\u00B0", 5f, 45f, 16f, 1f),
    // A bulb with no modifier: light spreads in every direction and gives hard shadows.
    BARE_BULB("Bare bulb", 2f, null, null, 0, 0, 0, 0),
    // Very far away, so its rays are parallel and its position only sets the angle.
    SUN("Sun", 1.2f, null, null, 0, 0, 0, 0);

    private final String displayName;
    private final float baseIntensity;
    private final String sizeName;
    private final String sizeFormat;
    private final float minSize;
    private final float maxSize;
    private final float defaultSize;
    private final float sizeStep;

    Equipment(String displayName, float baseIntensity, String sizeName, String sizeFormat,
              float minSize, float maxSize, float defaultSize, float sizeStep) {
        this.displayName = displayName;
        this.baseIntensity = baseIntensity;
        this.sizeName = sizeName;
        this.sizeFormat = sizeFormat;
        this.minSize = minSize;
        this.maxSize = maxSize;
        this.defaultSize = defaultSize;
        this.sizeStep = sizeStep;
    }

    public String getDisplayName() {
        return displayName;
    }

    /** Whether this equipment has a size control. */
    public boolean hasSize() {
        return sizeName != null;
    }

    /** "Size" for a softbox, "Beam" for a spotlight. */
    public String getSizeName() {
        return sizeName;
    }

    /** How to show the size, for example "%.1f m". */
    public String getSizeFormat() {
        return sizeFormat;
    }

    public float getMinSize() {
        return minSize;
    }

    public float getMaxSize() {
        return maxSize;
    }

    public float getDefaultSize() {
        return defaultSize;
    }

    public float getSizeStep() {
        return sizeStep;
    }

    /** Engine brightness at 0 stops; each stop doubles or halves it. */
    float getBaseIntensity() {
        return baseIntensity;
    }
}
