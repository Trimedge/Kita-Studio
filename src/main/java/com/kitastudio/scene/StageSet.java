package com.kitastudio.scene;

import com.jme3.asset.AssetManager;
import com.jme3.material.Material;
import com.jme3.math.Quaternion;
import com.jme3.math.Vector3f;
import com.jme3.math.ColorRGBA;
import com.jme3.math.FastMath;
import com.jme3.renderer.queue.RenderQueue.ShadowMode;
import com.jme3.scene.Geometry;
import com.jme3.scene.Mesh;
import com.jme3.scene.Node;
import com.jme3.scene.Spatial;
import com.jme3.scene.VertexBuffer;
import com.jme3.scene.shape.Box;
import java.io.File;
import java.io.IOException;

/**
 * A 3D backdrop built around the subject, as opposed to the flat picture of {@link Backdrop}:
 * a studio sweep, one of the built-in sets, or a 3D environment the user imported. One at a time.
 *
 * A sweep is the seamless paper roll of a real studio: the floor curves up into the back wall with
 * no corner, so the background has no visible line. Sweeps and built-in sets bring their own floor
 * and cover the plain studio floor while they are up.
 */
public class StageSet {

    /** What is up at the moment. */
    public enum Kind { NONE, SWEEP, BUILT_IN, FILE }

    public static final ColorRGBA WHITE_SWEEP = new ColorRGBA(0.92f, 0.92f, 0.92f, 1f);
    public static final ColorRGBA GREY_SWEEP = new ColorRGBA(0.42f, 0.42f, 0.42f, 1f);
    public static final ColorRGBA BLACK_SWEEP = new ColorRGBA(0.035f, 0.035f, 0.035f, 1f);

    // The sweep, in metres: how far it reaches to each side, how far towards the camera, where the floor
    // starts to curve up, how round the curve is, and how tall the back wall is.
    private static final float SWEEP_HALF_WIDTH = 12f;
    private static final float SWEEP_FRONT = 12f;
    private static final float SWEEP_BEND = -3f;
    private static final float SWEEP_RADIUS = 3f;
    private static final float SWEEP_HEIGHT = 12f;
    private static final int SWEEP_STEPS = 24;

    /** How far a set can be moved from the centre, in metres, and how much it can be shrunk or grown. */
    public static final float MAX_OFFSET = 10f;
    public static final float MIN_SCALE = 0.1f;
    public static final float MAX_SCALE = 5f;

    private final AssetManager assetManager;
    private final Node scene;
    private final Floor floor;
    private final Node holder = new Node("Stage set");

    private Kind kind = Kind.NONE;
    private final ColorRGBA sweepColour = new ColorRGBA(WHITE_SWEEP);
    private Material sweepMaterial;
    private BuiltInSet builtIn;
    private File file;
    // Where the whole set stands: metres from the centre, degrees turned, and how much it is scaled.
    // Its floor stays at height 0, so objects keep standing on it.
    private float x;
    private float z;
    private float turn;
    private float scale = 1f;
    // Reused when the set turns, so dragging the slider creates no new objects.
    private final Quaternion rotation = new Quaternion();

    public StageSet(AssetManager assetManager, Node scene, Floor floor) {
        this.assetManager = assetManager;
        this.scene = scene;
        this.floor = floor;
    }

    /** Shows a sweep in {@code colour}; if one is up already, only its colour changes (cheap enough to drag). */
    public void showSweep(ColorRGBA colour) {
        sweepColour.set(colour.r, colour.g, colour.b, 1f);
        if (kind == Kind.SWEEP) {
            sweepMaterial.setColor("Diffuse", sweepColour);
            return;
        }
        Geometry sweep = new Geometry("Sweep", sweepMesh());
        Material material = FlatFaces.plainMaterial(assetManager, sweepColour);
        sweep.setMaterial(material);
        sweep.setShadowMode(ShadowMode.Receive);
        put(Kind.SWEEP, sweep, true);
        // Kept after put(), which clears the previous set's state.
        sweepMaterial = material;
    }

    /** Shows one of the built-in sets. */
    public void showBuiltIn(BuiltInSet set) {
        Node built = switch (set) {
            case ROOM_CORNER -> roomCorner();
            case TABLETOP -> tabletop();
        };
        put(Kind.BUILT_IN, built, true);
        builtIn = set;
    }

    /**
     * Shows a 3D environment from the user's disk (glTF, GLB or OBJ). It keeps its own size and place,
     * since environments are usually made in metres around their own floor; the plain floor stays as the
     * user set it, in case the environment has none.
     */
    public void importFile(File environment) throws IOException {
        Spatial model = ModelFiles.load(assetManager, environment);
        model.setShadowMode(ShadowMode.CastAndReceive);
        put(Kind.FILE, model, false);
        file = environment;
    }

    /** Takes the set down; the plain floor comes back if the user wants it. */
    public void showNone() {
        holder.detachAllChildren();
        holder.removeFromParent();
        kind = Kind.NONE;
        builtIn = null;
        file = null;
        sweepMaterial = null;
        floor.setCovered(false);
    }

    public Kind getKind() {
        return kind;
    }

    /** The sweep's colour (the last one shown). Do not change it; use {@link #showSweep}. */
    public ColorRGBA getSweepColour() {
        return sweepColour;
    }

    /** The built-in set that is up, or null. */
    public BuiltInSet getBuiltIn() {
        return builtIn;
    }

    /** The imported environment file that is up, or null. */
    public File getFile() {
        return file;
    }

    /** Moves, turns and scales the set that is up; a newly shown set starts back in the middle at full size. */
    public void setPlacement(float x, float z, float turn, float scale) {
        this.x = FastMath.clamp(x, -MAX_OFFSET, MAX_OFFSET);
        this.z = FastMath.clamp(z, -MAX_OFFSET, MAX_OFFSET);
        this.turn = turn;
        this.scale = FastMath.clamp(scale, MIN_SCALE, MAX_SCALE);
        holder.setLocalTranslation(this.x, 0, this.z);
        holder.setLocalRotation(rotation.fromAngleNormalAxis(this.turn * FastMath.DEG_TO_RAD, Vector3f.UNIT_Y));
        holder.setLocalScale(this.scale);
    }

    /** Metres to the right of the centre (negative is left). */
    public float getX() {
        return x;
    }

    /** Metres towards the camera from the centre. */
    public float getZ() {
        return z;
    }

    /** Degrees turned around the upright axis. */
    public float getTurn() {
        return turn;
    }

    /** 1 is the set's own size. */
    public float getScale() {
        return scale;
    }

    private void put(Kind newKind, Spatial shape, boolean coversFloor) {
        showNone();
        holder.attachChild(shape);
        scene.attachChild(holder);
        kind = newKind;
        floor.setCovered(coversFloor);
        setPlacement(0, 0, 0, 1);
    }

    // ----- Building the sets -----

    // A sweep is one long strip: flat floor from the front, a quarter circle bending upwards, then the
    // back wall straight up. Each point along that path makes a line across the full width.
    private static Mesh sweepMesh() {
        int points = SWEEP_STEPS + 3;
        float[] path = new float[points * 4]; // z, y, and the way the surface faces (z, y)
        int p = 0;
        p = pathPoint(path, p, SWEEP_FRONT, 0, 0, 1);
        for (int i = 0; i <= SWEEP_STEPS; i++) {
            float t = FastMath.HALF_PI * i / SWEEP_STEPS;
            float s = FastMath.sin(t);
            float c = FastMath.cos(t);
            p = pathPoint(path, p, SWEEP_BEND - SWEEP_RADIUS * s, SWEEP_RADIUS - SWEEP_RADIUS * c, s, c);
        }
        pathPoint(path, p, SWEEP_BEND - SWEEP_RADIUS, SWEEP_HEIGHT, 1, 0);

        float[] positions = new float[points * 6];
        float[] normals = new float[points * 6];
        for (int i = 0; i < points; i++) {
            for (int side = 0; side < 2; side++) {
                int at = (i * 2 + side) * 3;
                positions[at] = side == 0 ? -SWEEP_HALF_WIDTH : SWEEP_HALF_WIDTH;
                positions[at + 1] = path[i * 4 + 1];
                positions[at + 2] = path[i * 4];
                normals[at] = 0;
                normals[at + 1] = path[i * 4 + 3];
                normals[at + 2] = path[i * 4 + 2];
            }
        }
        short[] indices = new short[(points - 1) * 6];
        for (int i = 0; i < points - 1; i++) {
            short left = (short) (i * 2);
            short right = (short) (i * 2 + 1);
            short nextRight = (short) (i * 2 + 3);
            short nextLeft = (short) (i * 2 + 2);
            System.arraycopy(new short[] {left, right, nextRight, left, nextRight, nextLeft}, 0, indices, i * 6, 6);
        }
        Mesh mesh = new Mesh();
        mesh.setBuffer(VertexBuffer.Type.Position, 3, positions);
        mesh.setBuffer(VertexBuffer.Type.Normal, 3, normals);
        mesh.setBuffer(VertexBuffer.Type.Index, 3, indices);
        mesh.updateBound();
        return mesh;
    }

    private static int pathPoint(float[] path, int at, float z, float y, float faceZ, float faceY) {
        path[at * 4] = z;
        path[at * 4 + 1] = y;
        path[at * 4 + 2] = faceZ;
        path[at * 4 + 3] = faceY;
        return at + 1;
    }

    private Node roomCorner() {
        ColorRGBA wood = new ColorRGBA(0.42f, 0.29f, 0.19f, 1f);
        ColorRGBA wall = new ColorRGBA(0.86f, 0.84f, 0.80f, 1f);
        Node room = new Node("Room corner");
        room.attachChild(box("Floor", 0, -0.05f, 1, 8, 0.05f, 8, wood, ShadowMode.Receive));
        room.attachChild(box("Back wall", 0, 2.5f, -6, 8, 2.5f, 0.1f, wall, ShadowMode.Receive));
        room.attachChild(box("Side wall", -7, 2.5f, 1, 0.1f, 2.5f, 8, wall, ShadowMode.Receive));
        return room;
    }

    // The table top is at height 0, where objects stand, so the room's floor is lower down.
    private Node tabletop() {
        ColorRGBA wood = new ColorRGBA(0.47f, 0.31f, 0.18f, 1f);
        ColorRGBA floorColour = new ColorRGBA(0.30f, 0.30f, 0.31f, 1f);
        ColorRGBA wall = new ColorRGBA(0.84f, 0.81f, 0.76f, 1f);
        float tableHeight = 0.78f;
        Node set = new Node("Tabletop");
        set.attachChild(box("Table top", 0, -0.04f, 0, 2.4f, 0.04f, 1.2f, wood, ShadowMode.CastAndReceive));
        for (int x = -1; x <= 1; x += 2) {
            for (int z = -1; z <= 1; z += 2) {
                set.attachChild(box("Table leg", x * 2.2f, -tableHeight / 2f - 0.04f, z * 1.0f,
                        0.05f, tableHeight / 2f - 0.04f, 0.05f, wood, ShadowMode.CastAndReceive));
            }
        }
        set.attachChild(box("Floor", 0, -tableHeight - 0.05f, 2, 10, 0.05f, 10, floorColour, ShadowMode.Receive));
        set.attachChild(box("Wall", 0, 1.6f, -3, 10, 2.4f, 0.1f, wall, ShadowMode.Receive));
        return set;
    }

    // A box centred at (x, y, z), reaching half-sizes hx, hy, hz in each direction.
    private Geometry box(String name, float x, float y, float z, float hx, float hy, float hz,
                         ColorRGBA colour, ShadowMode shadows) {
        Geometry box = new Geometry(name, new Box(hx, hy, hz));
        box.setLocalTranslation(x, y, z);
        box.setMaterial(FlatFaces.plainMaterial(assetManager, colour));
        box.setShadowMode(shadows);
        return box;
    }
}
