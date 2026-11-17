package com.kitastudio.camera;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;

/** The shape of the finished picture, written width:height; FREE keeps the view's shape. */
public final class AspectRatio {

    // The ids are the names these shapes had when this was an enum; scene files store them, so they must not change.
    public static final AspectRatio FREE = new AspectRatio("FREE", "Free", "Any shape", 0f, 0f);
    public static final AspectRatio SQUARE = new AspectRatio("SQUARE", "Square", "social posts", 1f, 1f);
    public static final AspectRatio PORTRAIT = new AspectRatio("PORTRAIT", "Portrait", "head shots", 4f, 5f);
    public static final AspectRatio CLASSIC = new AspectRatio("CLASSIC", "Classic", "camera prints", 3f, 2f);
    public static final AspectRatio FOUR_THIRDS =
            new AspectRatio("FOUR_THIRDS", "Four Thirds", "small cameras", 4f, 3f);
    public static final AspectRatio STORY = new AspectRatio("STORY", "Story", "phones", 9f, 16f);
    public static final AspectRatio WIDE = new AspectRatio("WIDE", "Widescreen", "screens", 16f, 9f);
    public static final AspectRatio CINEMA = new AspectRatio("CINEMA", "Cinema", "film scope", 2.39f, 1f);

    /** Every ready-made shape, in the order the menus show them. */
    public static final List<AspectRatio> PRESETS =
            List.of(FREE, SQUARE, PORTRAIT, CLASSIC, FOUR_THIRDS, STORY, WIDE, CINEMA);

    /** The id every custom shape has; its width and height are saved next to it. */
    public static final String CUSTOM_ID = "CUSTOM";
    public static final float MIN_SIDE = 0.1f;
    public static final float MAX_SIDE = 100f;
    // The long side may be at most 10 times the short side.
    public static final float MAX_STRETCH = 10f;

    private final String id;
    private final String label;
    private final String use;
    private final float width;
    private final float height;

    private AspectRatio(String id, String label, String use, float width, float height) {
        this.id = id;
        this.label = label;
        this.use = use;
        this.width = width;
        this.height = height;
    }

    /** Returns null if {@code width : height} can be used as a custom shape, or else a message for the user. */
    public static String checkCustom(float width, float height) {
        // Written as "not inside the range" so that NaN (which fails every comparison) is refused too.
        if (!(width >= MIN_SIDE && width <= MAX_SIDE && height >= MIN_SIDE && height <= MAX_SIDE)) {
            return "Use numbers from 0.1 to 100 for both sides.";
        }
        if (Math.max(width, height) / Math.min(width, height) > MAX_STRETCH) {
            return "That shape is too thin: keep the long side within 10 times the short side.";
        }
        return null;
    }

    /** A shape of the user's own; check it first with {@link #checkCustom}. */
    public static AspectRatio custom(float width, float height) {
        String problem = checkCustom(width, height);
        if (problem != null) {
            throw new IllegalArgumentException(problem);
        }
        return new AspectRatio(CUSTOM_ID, "Custom", "your own shape", width, height);
    }

    /** The ready-made shape with this id, or null if there is none. */
    public static AspectRatio preset(String id) {
        for (AspectRatio preset : PRESETS) {
            if (preset.id.equals(id)) {
                return preset;
            }
        }
        return null;
    }

    /** A side written for people: at most two decimals and no trailing zeros (16, 2.39, 10). */
    public static String format(float value) {
        return BigDecimal.valueOf(value).setScale(2, RoundingMode.HALF_UP).stripTrailingZeros().toPlainString();
    }

    public String getId() {
        return id;
    }

    public String getLabel() {
        return label;
    }

    /** What the shape is often used for, such as "head shots". */
    public String getUse() {
        return use;
    }

    public float getWidth() {
        return width;
    }

    public float getHeight() {
        return height;
    }

    public boolean isFree() {
        return width <= 0f;
    }

    public boolean isCustom() {
        return CUSTOM_ID.equals(id);
    }

    /** "Free", or the shape as width:height, such as "16:9". */
    public String getDisplayName() {
        return isFree() ? label : format(width) + ":" + format(height);
    }

    /** The largest centred rectangle of this shape inside a {@code width} x {@code height} area, as {x, y, width, height}. */
    public float[] fit(float width, float height) {
        if (isFree()) {
            return new float[] {0, 0, width, height};
        }
        float ratio = this.width / this.height;
        float fittedWidth = Math.min(width, height * ratio);
        float fittedHeight = fittedWidth / ratio;
        return new float[] {(width - fittedWidth) / 2f, (height - fittedHeight) / 2f, fittedWidth, fittedHeight};
    }
}
