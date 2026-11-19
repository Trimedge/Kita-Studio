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

/** Blender-style move gizmo drawn with the interface, so it keeps one size on screen and stays out of exports. */
final class MoveGizmo {

    static final int X = 0;
    static final int Y = 1;
    static final int Z = 2;
    private static final Vector3f[] AXES = {Vector3f.UNIT_X, Vector3f.UNIT_Y, Vector3f.UNIT_Z};
    private static final ColorRGBA[] COLOURS = {
        StudioStyle.rgb(0xF0455A), StudioStyle.rgb(0x8BD12F), StudioStyle.rgb(0x3D86F5)};
    static final ColorRGBA HIGHLIGHT = StudioStyle.rgb(0xFFD23F);
    private static final float ARROW_PIXELS = 90f;
    static final float THICKNESS = 3f;
    private static final float HEAD_PIXELS = 12f;
    private static final float HEAD_ANGLE = 0.45f;
    // Arrows shorter than this on screen point almost at the viewer and are hidden: too short to grab.
    private static final float MIN_ARROW_PIXELS = 14f;
    static final float GRAB_PIXELS = 9f;
    // In front of the framing aids, behind the docks (which sit at 10).
    static final float DEPTH = 5f;

    private final StudioCamera camera;
    private final Node node = new Node("Move gizmo");
    private final Geometry[][] strokes = new Geometry[3][3];
    private final Material[] materials = new Material[3];
    // Screen positions: the middle, then each shown arrow's tip.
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
        placeStroke(strokes[axis][0], middle.x, middle.y, FastMath.sqrt(dx * dx + dy * dy), angle, turn);
        placeStroke(strokes[axis][1], tips[axis].x, tips[axis].y, HEAD_PIXELS,
                angle + FastMath.PI - HEAD_ANGLE, turn);
        placeStroke(strokes[axis][2], tips[axis].x, tips[axis].y, HEAD_PIXELS,
                angle + FastMath.PI + HEAD_ANGLE, turn);
    }

    /** Lays a unit quad as a line from (x, y) at the angle, in screen pixels. */
    static void placeStroke(Geometry stroke, float x, float y, float length, float angle, Quaternion scratch) {
        float half = THICKNESS / 2f;
        stroke.setLocalScale(length, THICKNESS, 1f);
        stroke.setLocalRotation(scratch.fromAngles(0f, 0f, angle));
        stroke.setLocalTranslation(x + half * FastMath.sin(angle), y - half * FastMath.cos(angle), DEPTH);
    }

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

    private float distanceToArrow(int axis, float x, float y) {
        return distanceToSegment(middle.x, middle.y, tips[axis].x, tips[axis].y, x, y);
    }

    /** Screen distance from (x, y) to the segment a→b. */
    static float distanceToSegment(float ax, float ay, float bx, float by, float x, float y) {
        float dx = bx - ax;
        float dy = by - ay;
        float lengthSquared = dx * dx + dy * dy;
        float share = lengthSquared == 0f ? 0f
                : FastMath.clamp(((x - ax) * dx + (y - ay) * dy) / lengthSquared, 0f, 1f);
        float px = ax + dx * share - x;
        float py = ay + dy * share - y;
        return FastMath.sqrt(px * px + py * py);
    }

    void highlight(int axis) {
        if (axis == highlighted) {
            return;
        }
        highlighted = axis;
        for (int each = 0; each < 3; each++) {
            materials[each].setColor("Color", each == axis ? HIGHLIGHT : COLOURS[each]);
        }
    }

    /** NaN when the axis points along the ray, where any answer would jump about. */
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

    static Vector3f direction(int axis) {
        return AXES[axis];
    }
}
