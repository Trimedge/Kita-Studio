package com.kitastudio.lights;

/** The kinds of light the user can place, named as a photographer would. */
public enum Equipment {
    // Bigger softboxes spread wider.
    SOFTBOX("Softbox", 2.5f, "Size", "%.1f m", 0.3f, 2f, 1f, 0.1f),
    SPOTLIGHT("Spotlight", 3f, "Beam", "%.0f\u00B0", 5f, 45f, 16f, 1f),
    BARE_BULB("Bare bulb", 2f, null, null, 0, 0, 0, 0),
    // Rays are parallel; position only sets the angle.
    SUN("Sun", 1.2f, null, null, 0, 0, 0, 0),
    // Base intensity unused: it only bounces other lights.
    REFLECTOR("Reflector", 0f, "Size", "%.1f m", 0.5f, 1.5f, 1f, 0.1f);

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

    public boolean hasSize() {
        return sizeName != null;
    }

    public String getSizeName() {
        return sizeName;
    }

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

    public boolean isReflector() {
        return this == REFLECTOR;
    }

    /** Engine brightness at 0 stops; each stop doubles or halves it. */
    float getBaseIntensity() {
        return baseIntensity;
    }
}
