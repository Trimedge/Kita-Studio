package com.kitastudio.camera;

import java.util.ArrayList;
import java.util.List;

/**
 * Composition guides drawn over the crop, as in Lightroom's crop overlays. Lines are given in a unit square
 * (0 to 1, y up) and stretched over the crop; guides with a direction can be turned to any of four corners.
 */
public enum CompositionGuide {
    THIRDS("Rule of thirds", false),
    // Like thirds, but closer to the middle: 0.382 and 0.618.
    GOLDEN_RATIO("Golden ratio", false),
    DIAGONALS("Diagonals", false),
    // One diagonal and two lines meeting it at right angles.
    GOLDEN_TRIANGLES("Golden triangles", true),
    CENTRE("Centre cross", false),
    // Winds in towards the point of interest.
    GOLDEN_SPIRAL("Golden spiral", true);

    // The golden ratio, (1 + sqrt 5) / 2.
    private static final float PHI = 1.618034f;
    // Quarter circles in the spiral, and straight pieces per quarter circle.
    private static final int SPIRAL_TURNS = 9;
    private static final int ARC_PIECES = 12;

    private final String displayName;
    private final boolean turnable;

    CompositionGuide(String displayName, boolean turnable) {
        this.displayName = displayName;
        this.turnable = turnable;
    }

    public String getDisplayName() {
        return displayName;
    }

    /** Whether turning the guide changes it: symmetric guides look the same every way round. */
    public boolean isTurnable() {
        return turnable;
    }

    /** The guide stored under {@code id} in a scene file, or null for none or an unknown id. */
    public static CompositionGuide fromId(String id) {
        for (CompositionGuide guide : values()) {
            if (guide.name().equals(id)) {
                return guide;
            }
        }
        return null;
    }

    /**
     * The guide's straight lines in a unit square, four numbers each: x1, y1, x2, y2 (y counts up).
     *
     * @param turn   0 to 3: which corner a turnable guide points to (bit 0 mirrors left-right, bit 1 up-down)
     * @param aspect the crop's width over its height: triangles need it for their right angles, and an upright
     *               crop gets the spiral along its long side
     */
    public float[] lines(int turn, float aspect) {
        boolean portrait = aspect < 1f;
        List<float[]> out = new ArrayList<>();
        switch (this) {
            case THIRDS -> grid(out, 1f / 3f);
            case GOLDEN_RATIO -> grid(out, 1f - 1f / PHI);
            case DIAGONALS -> {
                out.add(new float[] {0, 0, 1, 1});
                out.add(new float[] {0, 1, 1, 0});
            }
            case GOLDEN_TRIANGLES -> triangles(out, aspect);
            case CENTRE -> {
                out.add(new float[] {0.5f, 0, 0.5f, 1});
                out.add(new float[] {0, 0.5f, 1, 0.5f});
            }
            case GOLDEN_SPIRAL -> spiral(out, portrait);
            default -> { }
        }
        float[] flat = new float[out.size() * 4];
        for (int i = 0; i < out.size(); i++) {
            float[] line = out.get(i);
            for (int end = 0; end < 4; end += 2) {
                float x = line[end];
                float y = line[end + 1];
                flat[i * 4 + end] = (turn & 1) != 0 ? 1f - x : x;
                flat[i * 4 + end + 1] = (turn & 2) != 0 ? 1f - y : y;
            }
        }
        return flat;
    }

    // Two upright and two level lines, {@code share} in from each edge.
    private static void grid(List<float[]> out, float share) {
        for (float at : new float[] {share, 1f - share}) {
            out.add(new float[] {at, 0, at, 1});
            out.add(new float[] {0, at, 1, at});
        }
    }

    // The diagonal from bottom left to top right, and from the other two corners the shortest line to it, worked
    // out on the crop's real shape so they meet the diagonal at right angles on screen.
    private static void triangles(List<float[]> out, float aspect) {
        out.add(new float[] {0, 0, 1, 1});
        out.add(foot(0, 1, aspect, 1));
        out.add(foot(aspect, 0, aspect, 1));
    }

    // From corner (cx, cy) of a width x height frame to the nearest point on its diagonal, in unit shares.
    private static float[] foot(float cx, float cy, float width, float height) {
        float t = (cx * width + cy * height) / (width * width + height * height);
        return new float[] {cx / width, cy / height, t, t};
    }

    // A golden spiral drawn as quarter circles in ever smaller squares cut from a golden rectangle: left, top,
    // right, bottom, and round again. For upright crops the same spiral is drawn with x and y swapped.
    private static void spiral(List<float[]> out, boolean portrait) {
        float x = 0;
        float y = 0;
        float w = PHI;
        float h = 1;
        for (int step = 0; step < SPIRAL_TURNS; step++) {
            float side = (step % 2 == 0) ? h : w;
            float cx;
            float cy;
            float from;
            switch (step % 4) {
                case 0 -> {
                    // Square on the left; the arc bends round its bottom-right corner.
                    cx = x + side;
                    cy = y;
                    from = 180f;
                    x += side;
                    w -= side;
                }
                case 1 -> {
                    // Square at the top; round its bottom-left corner.
                    cx = x;
                    cy = y + h - side;
                    from = 90f;
                    h -= side;
                }
                case 2 -> {
                    // Square on the right; round its top-left corner.
                    cx = x + w - side;
                    cy = y + side;
                    from = 0f;
                    w -= side;
                }
                default -> {
                    // Square at the bottom; round its top-right corner.
                    cx = x + side;
                    cy = y + side;
                    from = -90f;
                    y += side;
                    h -= side;
                }
            }
            arc(out, cx, cy, side, from, portrait);
        }
    }

    // A quarter circle turning clockwise from angle {@code from} (degrees), scaled from the golden rectangle
    // (PHI x 1) into the unit square.
    private static void arc(List<float[]> out, float cx, float cy, float radius, float from, boolean portrait) {
        float lastX = 0;
        float lastY = 0;
        for (int i = 0; i <= ARC_PIECES; i++) {
            double angle = Math.toRadians(from - 90.0 * i / ARC_PIECES);
            float px = (float) (cx + radius * Math.cos(angle)) / PHI;
            float py = (float) (cy + radius * Math.sin(angle));
            if (portrait) {
                float swap = px;
                px = py;
                py = swap;
            }
            if (i > 0) {
                out.add(new float[] {lastX, lastY, px, py});
            }
            lastX = px;
            lastY = py;
        }
    }
}
