package com.kitastudio.camera;

/**
 * The shape of the finished picture. The view shows the crop as a frame, and exports are cut to it.
 * Width divided by height; FREE keeps whatever shape the view has.
 */
public enum AspectRatio {
    FREE("Free", 0f),
    SQUARE("1:1", 1f),
    PORTRAIT("4:5", 4f / 5f),
    CLASSIC("3:2", 3f / 2f),
    WIDE("16:9", 16f / 9f);

    private final String displayName;
    private final float ratio;

    AspectRatio(String displayName, float ratio) {
        this.displayName = displayName;
        this.ratio = ratio;
    }

    public String getDisplayName() {
        return displayName;
    }

    /**
     * The largest rectangle of this shape that fits in a {@code width} x {@code height} area, centred.
     * Returns {x, y, width, height} in the same units.
     */
    public float[] fit(float width, float height) {
        if (ratio <= 0f) {
            return new float[] {0, 0, width, height};
        }
        float fittedWidth = Math.min(width, height * ratio);
        float fittedHeight = fittedWidth / ratio;
        return new float[] {(width - fittedWidth) / 2f, (height - fittedHeight) / 2f, fittedWidth, fittedHeight};
    }
}
