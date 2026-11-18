package com.kitastudio.camera;

/** The tone sliders photographers know from Lightroom; each runs from -100 to +100, 0 leaves the picture alone. */
public enum ToneControl {
    CONTRAST("Contrast"),
    HIGHLIGHTS("Highlights"),
    SHADOWS("Shadows"),
    WHITES("Whites"),
    BLACKS("Blacks");

    public static final float MIN = -100f;
    public static final float MAX = 100f;

    private final String displayName;

    ToneControl(String displayName) {
        this.displayName = displayName;
    }

    public String getDisplayName() {
        return displayName;
    }
}
