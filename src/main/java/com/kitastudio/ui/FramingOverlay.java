package com.kitastudio.ui;

import com.jme3.math.ColorRGBA;
import com.jme3.math.FastMath;
import com.jme3.math.Quaternion;
import com.jme3.math.Vector3f;
import com.jme3.scene.Node;
import com.kitastudio.camera.AspectRatio;
import com.kitastudio.camera.CompositionGuide;
import com.simsilica.lemur.Panel;
import com.simsilica.lemur.component.QuadBackgroundComponent;
import java.util.ArrayList;
import java.util.List;

/** Framing aids over the 3D view (guides, dark bands outside the crop), never in the exported photo. */
final class FramingOverlay {

    private static final ColorRGBA MASK = new ColorRGBA(0f, 0f, 0f, 0.55f);
    private static final ColorRGBA LINE = new ColorRGBA(1f, 1f, 1f, 0.45f);
    private static final float LINE_WIDTH = 1f;

    private final Node node = new Node("Framing");
    private final Panel[] masks = new Panel[4];
    // Thin panels, one per straight piece of the guide; kept and reused as the guide changes.
    private final List<Panel> lines = new ArrayList<>();

    private AspectRatio aspect = AspectRatio.FREE;
    private CompositionGuide guide;
    private int turn;
    // The crop inside the view, {x, y, width, height} as shares of the view (y from the top).
    private float[] crop = {0, 0, 1, 1};

    FramingOverlay(Node gui) {
        for (int i = 0; i < 4; i++) {
            masks[i] = panel(MASK);
        }
        gui.attachChild(node);
    }

    AspectRatio getAspect() {
        return aspect;
    }

    void setAspect(AspectRatio aspect) {
        this.aspect = aspect;
    }

    CompositionGuide getGuide() {
        return guide;
    }

    /** 0 to 3: which corner a spiral or the golden triangles point to. */
    int getTurn() {
        return turn;
    }

    void setGuide(CompositionGuide guide, int turn) {
        this.guide = guide;
        this.turn = turn & 3;
    }

    /** The part of the view the export keeps: {x, y, width, height} as shares of the view, y from the top. */
    float[] getCrop() {
        return crop.clone();
    }

    void layout(float x, float y, float width, float height) {
        float[] fitted = aspect.fit(width, height);
        crop = new float[] {fitted[0] / width, fitted[1] / height, fitted[2] / width, fitted[3] / height};
        float cropX = x + fitted[0];
        float cropY = y + fitted[1];
        float cropW = fitted[2];
        float cropH = fitted[3];

        boolean masked = !aspect.isFree();
        place(masks[0], masked, x, cropY + cropH, width, y + height - (cropY + cropH));
        place(masks[1], masked, x, y, width, cropY - y);
        place(masks[2], masked, x, cropY, cropX - x, cropH);
        place(masks[3], masked, cropX + cropW, cropY, x + width - (cropX + cropW), cropH);

        float[] guideLines = guide == null || cropW < 1 || cropH < 1 ? new float[0] : guide.lines(turn, cropW / cropH);
        int count = guideLines.length / 4;
        while (lines.size() < count) {
            lines.add(panel(LINE));
        }
        for (int i = 0; i < lines.size(); i++) {
            if (i < count) {
                int at = i * 4;
                drawLine(lines.get(i), cropX + guideLines[at] * cropW, cropY + guideLines[at + 1] * cropH,
                        cropX + guideLines[at + 2] * cropW, cropY + guideLines[at + 3] * cropH);
            } else {
                lines.get(i).removeFromParent();
            }
        }
    }

    private void drawLine(Panel line, float x1, float y1, float x2, float y2) {
        float length = FastMath.sqrt((x2 - x1) * (x2 - x1) + (y2 - y1) * (y2 - y1));
        if (length < 0.5f) {
            line.removeFromParent();
            return;
        }
        line.setPreferredSize(new Vector3f(length, LINE_WIDTH, 0));
        line.setLocalRotation(new Quaternion().fromAngles(0, 0, FastMath.atan2(y2 - y1, x2 - x1)));
        // Lemur panels hang down from their top-left corner; half the width above the line keeps it centred.
        line.setLocalTranslation(x1, y1 + LINE_WIDTH / 2f, 0);
        node.attachChild(line);
    }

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
