package com.kitastudio.ui;

import com.jme3.asset.AssetManager;
import com.jme3.material.Material;
import com.jme3.math.ColorRGBA;
import com.jme3.math.FastMath;
import com.jme3.math.Quaternion;
import com.jme3.math.Vector3f;
import com.jme3.scene.Geometry;
import com.jme3.scene.Node;
import com.jme3.scene.Spatial.CullHint;
import com.jme3.scene.shape.Quad;
import com.kitastudio.camera.StudioCamera;

/** The selected object's turn ring and size knob, drawn with the interface like {@link MoveGizmo}. */
final class TurnSizeHandles {

    static final int TURN = 0;
    static final int SIZE = 1;
    // Outside the move arrows, which reach 90 pixels.
    private static final float RING_PIXELS = 110f;
    private static final int RING_SEGMENTS = 48;
    private static final float[] COS = new float[RING_SEGMENTS];
    private static final float[] SIN = new float[RING_SEGMENTS];
    // The knob sits up-right of the middle, with a line leading to it.
    private static final float SIZE_PIXELS = 64f;
    private static final float LINE_START_PIXELS = 24f;
    private static final float KNOB_PIXELS = 12f;
    private static final float KNOB_GRAB_PIXELS = KNOB_PIXELS / 2f + 3f;
    private static final float DIAGONAL = FastMath.cos(FastMath.QUARTER_PI);
    private static final ColorRGBA COLOUR = StudioStyle.rgb(0xE6E6E6);
    // A ring seen nearly edge-on flattens to a line nobody can grab along: hidden below this share of a full circle.
    private static final float MIN_RING_SHARE = 0.1f;

    static {
        for (int i = 0; i < RING_SEGMENTS; i++) {
            float angle = FastMath.TWO_PI * i / RING_SEGMENTS;
            COS[i] = FastMath.cos(angle);
            SIN[i] = FastMath.sin(angle);
        }
    }

    private final StudioCamera camera;
    private final Node node = new Node("Turn and size handles");
    private final Node ringNode = new Node("Turn ring");
    private final Geometry[] ring = new Geometry[RING_SEGMENTS];
    private final Geometry line;
    private final Geometry knob;
    private final Material ringMaterial;
    private final Material knobMaterial;
    // Reused every frame (AGENTS.md rule 3).
    private final Vector3f[] ringPoints = new Vector3f[RING_SEGMENTS];
    private final Vector3f middle = new Vector3f();
    private final Vector3f centre = new Vector3f();
    private final Vector3f world = new Vector3f();
    private final Quaternion turn = new Quaternion();

    private boolean visible;
    private boolean ringShown;
    private boolean seenFromAbove;
    private int highlighted = -1;
    private float knobX;
    private float knobY;

    TurnSizeHandles(Node gui, AssetManager assets, StudioCamera camera) {
        this.camera = camera;
        Quad unit = new Quad(1f, 1f);
        ringMaterial = new Material(assets, "Common/MatDefs/Misc/Unshaded.j3md");
        ringMaterial.setColor("Color", COLOUR.clone());
        knobMaterial = new Material(assets, "Common/MatDefs/Misc/Unshaded.j3md");
        knobMaterial.setColor("Color", COLOUR.clone());
        for (int i = 0; i < RING_SEGMENTS; i++) {
            ring[i] = new Geometry("Turn ring stroke", unit);
            ring[i].setMaterial(ringMaterial);
            ringNode.attachChild(ring[i]);
            ringPoints[i] = new Vector3f();
        }
        line = new Geometry("Size line", unit);
        line.setMaterial(knobMaterial);
        knob = new Geometry("Size knob", unit);
        knob.setMaterial(knobMaterial);
        node.attachChild(ringNode);
        node.attachChild(line);
        node.attachChild(knob);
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
        updateRing();
        knobX = middle.x + SIZE_PIXELS * DIAGONAL;
        knobY = middle.y + SIZE_PIXELS * DIAGONAL;
        MoveGizmo.placeStroke(line, middle.x + LINE_START_PIXELS * DIAGONAL, middle.y + LINE_START_PIXELS * DIAGONAL,
                SIZE_PIXELS - LINE_START_PIXELS, FastMath.QUARTER_PI, turn);
        knob.setLocalScale(KNOB_PIXELS, KNOB_PIXELS, 1f);
        knob.setLocalTranslation(knobX - KNOB_PIXELS / 2f, knobY - KNOB_PIXELS / 2f, MoveGizmo.DEPTH);
    }

    // A level circle round the middle, the radius that shows as RING_PIXELS across the view at this distance.
    private void updateRing() {
        float radius = RING_PIXELS / Math.max(camera.pixelsPerMetreAt(centre), 0.0001f);
        boolean inFront = true;
        for (int i = 0; i < RING_SEGMENTS; i++) {
            world.set(COS[i], 0f, SIN[i]).multLocal(radius).addLocal(centre);
            camera.screenPoint(world, ringPoints[i]);
            inFront &= ringPoints[i].z > 0f;
        }
        float area = ringArea(ringPoints, RING_SEGMENTS);
        ringShown = inFront && FastMath.abs(area) >= MIN_RING_SHARE * FastMath.PI * RING_PIXELS * RING_PIXELS;
        // The points run from +X towards +Z, which is clockwise on screen when seen from above.
        seenFromAbove = area < 0f;
        ringNode.setCullHint(ringShown ? CullHint.Inherit : CullHint.Always);
        if (!ringShown) {
            return;
        }
        for (int i = 0; i < RING_SEGMENTS; i++) {
            Vector3f from = ringPoints[i];
            Vector3f to = ringPoints[(i + 1) % RING_SEGMENTS];
            float dx = to.x - from.x;
            float dy = to.y - from.y;
            MoveGizmo.placeStroke(ring[i], from.x, from.y, FastMath.sqrt(dx * dx + dy * dy),
                    FastMath.atan2(dy, dx), turn);
        }
    }

    /** {@link #TURN}, {@link #SIZE}, or -1 when the pointer is on neither. The knob wins where they overlap. */
    int handleAt(float x, float y) {
        if (!visible) {
            return -1;
        }
        if (FastMath.abs(x - knobX) <= KNOB_GRAB_PIXELS && FastMath.abs(y - knobY) <= KNOB_GRAB_PIXELS) {
            return SIZE;
        }
        if (!ringShown) {
            return -1;
        }
        for (int i = 0; i < RING_SEGMENTS; i++) {
            Vector3f from = ringPoints[i];
            Vector3f to = ringPoints[(i + 1) % RING_SEGMENTS];
            if (MoveGizmo.distanceToSegment(from.x, from.y, to.x, to.y, x, y) <= MoveGizmo.GRAB_PIXELS) {
                return TURN;
            }
        }
        return -1;
    }

    void highlight(int handle) {
        if (handle == highlighted) {
            return;
        }
        highlighted = handle;
        ringMaterial.setColor("Color", handle == TURN ? MoveGizmo.HIGHLIGHT : COLOUR);
        knobMaterial.setColor("Color", handle == SIZE ? MoveGizmo.HIGHLIGHT : COLOUR);
    }

    /** The object's middle on screen, in pixels; callers copy it. */
    Vector3f middle() {
        return middle;
    }

    /** False when the camera is below the object's middle, where the ring shows mirrored. */
    boolean isSeenFromAbove() {
        return seenFromAbove;
    }

    /** Signed area of the polygon on screen: positive when the points run counter-clockwise. */
    static float ringArea(Vector3f[] points, int count) {
        float twice = 0f;
        for (int i = 0; i < count; i++) {
            Vector3f a = points[i];
            Vector3f b = points[(i + 1) % count];
            twice += a.x * b.y - b.x * a.y;
        }
        return twice / 2f;
    }

    /** The same angle within (-π, π]. */
    static float wrapRadians(float angle) {
        return angle - FastMath.TWO_PI * (float) Math.ceil((angle - FastMath.PI) / FastMath.TWO_PI);
    }

    /** The same angle within [-180, 180). */
    static float wrapDegrees(float degrees) {
        return degrees - 360f * (float) Math.floor((degrees + 180f) / 360f);
    }
}
