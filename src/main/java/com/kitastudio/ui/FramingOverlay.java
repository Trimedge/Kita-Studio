package com.kitastudio.ui;

import com.jme3.math.ColorRGBA;
import com.jme3.math.Vector3f;
import com.jme3.scene.Node;
import com.kitastudio.camera.AspectRatio;
import com.simsilica.lemur.Panel;
import com.simsilica.lemur.component.QuadBackgroundComponent;

/**
 * Framing aids drawn over the 3D view, never in the exported photo: a rule-of-thirds grid, and dark
 * bands outside the chosen aspect ratio so the user sees exactly what will be exported.
 */
final class FramingOverlay {

    private static final ColorRGBA MASK = new ColorRGBA(0f, 0f, 0f, 0.55f);
    private static final ColorRGBA LINE = new ColorRGBA(1f, 1f, 1f, 0.45f);

    private final Node node = new Node("Framing");
    // Dark bands: above, below, left and right of the crop.
    private final Panel[] masks = new Panel[4];
    // Grid lines: two upright, two across.
    private final Panel[] lines = new Panel[4];

    private AspectRatio aspect = AspectRatio.FREE;
    private boolean grid;
    // The crop inside the view, {x, y, width, height} as shares of the view (y from the top).
    private float[] crop = {0, 0, 1, 1};

    FramingOverlay(Node gui) {
        for (int i = 0; i < 4; i++) {
            masks[i] = panel(MASK);
            lines[i] = panel(LINE);
        }
        gui.attachChild(node);
    }

    AspectRatio getAspect() {
        return aspect;
    }

    void setAspect(AspectRatio aspect) {
        this.aspect = aspect;
    }

    boolean isGridOn() {
        return grid;
    }

    void setGrid(boolean on) {
        grid = on;
    }

    /** The part of the view the export keeps: {x, y, width, height} as shares of the view, y from the top. */
    float[] getCrop() {
        return crop.clone();
    }

    /** Redraws the aids for a view at ({@code x}, {@code y}) of {@code width} x {@code height} pixels. */
    void layout(float x, float y, float width, float height) {
        float[] fitted = aspect.fit(width, height);
        crop = new float[] {fitted[0] / width, fitted[1] / height, fitted[2] / width, fitted[3] / height};
        float cropX = x + fitted[0];
        float cropY = y + fitted[1];
        float cropW = fitted[2];
        float cropH = fitted[3];

        boolean masked = aspect != AspectRatio.FREE;
        place(masks[0], masked, x, cropY + cropH, width, y + height - (cropY + cropH));
        place(masks[1], masked, x, y, width, cropY - y);
        place(masks[2], masked, x, cropY, cropX - x, cropH);
        place(masks[3], masked, cropX + cropW, cropY, x + width - (cropX + cropW), cropH);

        place(lines[0], grid, cropX + cropW / 3f, cropY, 1, cropH);
        place(lines[1], grid, cropX + cropW * 2f / 3f, cropY, 1, cropH);
        place(lines[2], grid, cropX, cropY + cropH / 3f, cropW, 1);
        place(lines[3], grid, cropX, cropY + cropH * 2f / 3f, cropW, 1);
    }

    // Shows a rectangle with its bottom-left corner at (x, y), or hides it.
    private void place(Panel panel, boolean show, float x, float y, float width, float height) {
        if (!show || width < 1 || height < 1) {
            panel.removeFromParent();
            return;
        }
        panel.setPreferredSize(new Vector3f(width, height, 0));
        // Lemur panels hang down from their top-left corner.
        panel.setLocalTranslation(x, y + height, 0);
        node.attachChild(panel);
    }

    private static Panel panel(ColorRGBA colour) {
        Panel panel = new Panel(StudioStyle.OVERLAY, StudioStyle.NAME);
        panel.setBackground(new QuadBackgroundComponent(colour));
        return panel;
    }
}
