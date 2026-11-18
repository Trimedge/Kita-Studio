package com.kitastudio.ui;

import com.jme3.asset.AssetManager;
import com.jme3.material.Material;
import com.jme3.math.ColorRGBA;
import com.jme3.math.FastMath;
import com.jme3.math.Quaternion;
import com.jme3.math.Ray;
import com.jme3.math.Vector3f;
import com.jme3.scene.Geometry;
import com.jme3.scene.Node;
import com.jme3.scene.Spatial.CullHint;
import com.jme3.scene.shape.Quad;
import com.kitastudio.camera.StudioCamera;

/**
 * The move gizmo, as in Blender: three arrows from the selected object's middle (or the selected light), red along
 * X (left/right), green along Y (up) and blue along Z (front/back). Dragging an arrow moves it along that axis only.
 * Drawn with the interface, so it keeps one size on screen, is never blurred or in exports, and docks cover it.
 */
final class MoveGizmo {

    /** The three axes, as indexes into {@link #AXES}. */
    static final int X = 0;
    static final int Y = 1;
    static final int Z = 2;
    private static final Vector3f[] AXES = {Vector3f.UNIT_X, Vector3f.UNIT_Y, Vector3f.UNIT_Z};
    private static final ColorRGBA[] COLOURS = {
        StudioStyle.rgb(0xF0455A), StudioStyle.rgb(0x8BD12F), StudioStyle.rgb(0x3D86F5)};
    private static final ColorRGBA HIGHLIGHT = StudioStyle.rgb(0xFFD23F);
    // An arrow pointing straight across the view is this long; foreshortened ones are shorter.
    private static final float ARROW_PIXELS = 90f;
    private static final float THICKNESS = 3f;
    private static final float HEAD_PIXELS = 12f;
    private static final float HEAD_ANGLE = 0.45f;
    // Arrows shorter than this on screen point almost at the viewer and are hidden: too short to grab.
    private static final float MIN_ARROW_PIXELS = 14f;
    // How near the pointer must be to an arrow to grab it.
    private static final float GRAB_PIXELS = 9f;
    // In front of the framing aids, behind the docks (which sit at 10).
    private static final float DEPTH = 5f;

    private final StudioCamera camera;
    private final Node node = new Node("Move gizmo");
    // Per axis: the shaft and the two strokes of the arrowhead.
    private final Geometry[][] strokes = new Geometry[3][3];
    private final Material[] materials = new Material[3];
    // Screen positions this frame: the middle, and the tip of each arrow (shown arrows only).
    private final Vector3f middle = new Vector3f();
    private final Vector3f[] tips = {new Vector3f(), new Vector3f(), new Vector3f()};
    private final boolean[] shown = new boolean[3];
    // Reused every frame (AGENTS.md rule 3).
    private final Vector3f centre = new Vector3f();
    private final Vector3f end = new Vector3f();
    private final Quaternion turn = new Quaternion();

    private boolean visible;
    private int highlighted = -1;

    MoveGizmo(Node gui, AssetManager assets, StudioCamera camera) {
        this.camera = camera;
        Quad unit = new Quad(1f, 1f);
        for (int axis = 0; axis < 3; axis++) {
            materials[axis] = new Material(assets, "Common/MatDefs/Misc/Unshaded.j3md");
            materials[axis].setColor("Color", COLOURS[axis].clone());
            for (int part = 0; part < 3; part++) {
                Geometry stroke = new Geometry("Gizmo stroke", unit);
                stroke.setMaterial(materials[axis]);
                strokes[axis][part] = stroke;
                node.attachChild(stroke);
            }
        }
        node.setCullHint(CullHint.Always);
        gui.attachChild(node);
    }

    /** Call every frame with the selected object's middle or light's position, or null to hide the gizmo. */
    void update(Vector3f objectMiddle) {
        visible = objectMiddle != null;
        if (visible) {
            centre.set(objectMiddle);
            camera.screenPoint(centre, middle);
            // Behind the camera, or past its far edge: nothing to show.
            visible = middle.z > 0f && middle.z < 1f;
        }
        node.setCullHint(visible ? CullHint.Inherit : CullHint.Always);
        if (!visible) {
            return;
        }
        // The arrows' length in the scene that shows as ARROW_PIXELS across the view at this distance.
        float length = ARROW_PIXELS / Math.max(camera.pixelsPerMetreAt(centre), 0.0001f);
        for (int axis = 0; axis < 3; axis++) {
            end.set(AXES[axis]).multLocal(length).addLocal(centre);
            camera.screenPoint(end, tips[axis]);
            float dx = tips[axis].x - middle.x;
            float dy = tips[axis].y - middle.y;
            shown[axis] = dx * dx + dy * dy >= MIN_ARROW_PIXELS * MIN_ARROW_PIXELS && tips[axis].z > 0f;
            for (Geometry stroke : strokes[axis]) {
                stroke.setCullHint(shown[axis] ? CullHint.Inherit : CullHint.Always);
            }
            if (shown[axis]) {
                drawArrow(axis, dx, dy);
            }
        }
    }

    private void drawArrow(int axis, float dx, float dy) {
        float angle = FastMath.atan2(dy, dx);
        stroke(strokes[axis][0], middle.x, middle.y, FastMath.sqrt(dx * dx + dy * dy), angle);
        // The head: two short strokes going back from the tip, either side of the shaft.
        stroke(strokes[axis][1], tips[axis].x, tips[axis].y, HEAD_PIXELS, angle + FastMath.PI - HEAD_ANGLE);
        stroke(strokes[axis][2], tips[axis].x, tips[axis].y, HEAD_PIXELS, angle + FastMath.PI + HEAD_ANGLE);
    }

    // A unit square stretched into a line from (x, y), {@code length} long at {@code angle}, centred on the line.
    private void stroke(Geometry stroke, float x, float y, float length, float angle) {
        float half = THICKNESS / 2f;
        stroke.setLocalScale(length, THICKNESS, 1f);
        stroke.setLocalRotation(turn.fromAngles(0f, 0f, angle));
        stroke.setLocalTranslation(x + half * FastMath.sin(angle), y - half * FastMath.cos(angle), DEPTH);
    }

    /** The axis whose arrow is under a window point (pixels from the bottom left), or -1. */
    int axisAt(float x, float y) {
        if (!visible) {
            return -1;
        }
        int nearest = -1;
        float best = GRAB_PIXELS;
        for (int axis = 0; axis < 3; axis++) {
            if (!shown[axis]) {
                continue;
            }
            float distance = distanceToArrow(axis, x, y);
            if (distance <= best) {
                best = distance;
                nearest = axis;
            }
        }
        return nearest;
    }

    // Distance from (x, y) to the arrow's shaft, in pixels.
    private float distanceToArrow(int axis, float x, float y) {
        float ax = tips[axis].x - middle.x;
        float ay = tips[axis].y - middle.y;
        float share = FastMath.clamp(((x - middle.x) * ax + (y - middle.y) * ay) / (ax * ax + ay * ay), 0f, 1f);
        float px = middle.x + ax * share - x;
        float py = middle.y + ay * share - y;
        return FastMath.sqrt(px * px + py * py);
    }

    /** Draws {@code axis}'s arrow highlighted (under the pointer or being dragged); -1 for none. */
    void highlight(int axis) {
        if (axis == highlighted) {
            return;
        }
        highlighted = axis;
        for (int each = 0; each < 3; each++) {
            materials[each].setColor("Color", each == axis ? HIGHLIGHT : COLOURS[each]);
        }
    }

    /**
     * How far along {@code axis} (in metres from {@code origin}) the line through {@code origin} comes nearest
     * to {@code ray}; NaN when the axis points along the ray, where any answer would jump about.
     */
    static float along(int axis, Vector3f origin, Ray ray, Vector3f scratch) {
        Vector3f direction = AXES[axis];
        float facing = direction.dot(ray.getDirection());
        float denominator = 1f - facing * facing;
        if (denominator < 0.0001f) {
            return Float.NaN;
        }
        Vector3f fromRay = scratch.set(origin).subtractLocal(ray.getOrigin());
        return (facing * fromRay.dot(ray.getDirection()) - fromRay.dot(direction)) / denominator;
    }

    /** The unit vector of an axis. */
    static Vector3f direction(int axis) {
        return AXES[axis];
    }
}
