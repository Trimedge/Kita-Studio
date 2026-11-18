package com.kitastudio.camera;

import com.jme3.input.FlyByCamera;
import com.jme3.math.FastMath;
import com.jme3.math.Quaternion;
import com.jme3.math.Ray;
import com.jme3.math.Vector2f;
import com.jme3.math.Vector3f;
import com.jme3.renderer.Camera;
import java.util.Locale;

/**
 * The virtual camera, set in photography terms. Converts focal length in millimetres into the engine's field of
 * view and aperture and focus into depth of field (AGENTS.md rule 2), and can be locked once the shot is framed.
 */
public class StudioCamera {

    public static final float MIN_FOCAL_LENGTH = 14f;
    public static final float MAX_FOCAL_LENGTH = 200f;
    public static final float DEFAULT_FOCAL_LENGTH = 50f;
    /** The f-numbers a lens offers, in third stops, as printed on real lenses (f/1.4 is wide open). */
    public static final float[] APERTURES = {1.4f, 1.6f, 1.8f, 2f, 2.2f, 2.5f, 2.8f, 3.2f, 3.5f, 4f, 4.5f, 5f,
        5.6f, 6.3f, 7.1f, 8f, 9f, 10f, 11f, 13f, 14f, 16f, 18f, 20f, 22f};
    public static final float DEFAULT_APERTURE = 8f;
    // In metres; the default is about where a new scene's camera stands from the subject.
    public static final float MIN_FOCUS_DISTANCE = 0.3f;
    public static final float MAX_FOCUS_DISTANCE = 50f;
    public static final float DEFAULT_FOCUS_DISTANCE = 9f;

    // A full-frame sensor is 36 x 24 mm; the engine's field of view is measured vertically, so use 24.
    private static final float SENSOR_HEIGHT_MM = 24f;
    private static final float NEAR = 0.1f;
    private static final float FAR = 1000f;
    // Stop tilting just before straight up or down, where left and right would flip over.
    private static final float MIN_UP_Y = 0.05f;
    // Orbiting: never closer than this (metres), and never higher or lower than this (radians, about 85 degrees),
    // where the view would flip over. Each wheel step of a dolly keeps 90 % of the distance.
    private static final float MIN_ORBIT_DISTANCE = 0.3f;
    private static final float MAX_ORBIT_ELEVATION = 1.48f;
    private static final float DOLLY_STEP = 0.9f;
    // Orbiting keeps the camera at least this high, in metres.
    private static final float MIN_CAMERA_HEIGHT = 0.05f;

    private final Camera camera;
    private final FlyByCamera mover;
    private final PostProcessing post;
    private float focalLength;
    private float aperture = DEFAULT_APERTURE;
    private float focusDistance = DEFAULT_FOCUS_DISTANCE;
    private boolean locked;
    // The window size and view rectangle before an export frame, put back afterwards.
    private int windowWidth;
    private int windowHeight;
    private final float[] viewArea = new float[4];

    // Reused by turn(), which runs every frame while an arrow key is held.
    private final Quaternion rotation = new Quaternion();
    private final Quaternion step = new Quaternion();
    private final Vector3f axis = new Vector3f();
    // Reused by rayThrough(), which runs on every mouse move while an object is dragged.
    private final Vector2f screenPoint = new Vector2f();
    private final Vector3f farPoint = new Vector3f();
    private final Vector3f offset = new Vector3f();
    // Reused by the projection helpers, which run every frame while the move gizmo shows.
    private final Vector3f sideways = new Vector3f();
    private final Vector3f nearScreen = new Vector3f();
    private final Vector3f farScreen = new Vector3f();

    /** {@code post} draws the depth of field this camera's lens and focus give. */
    public StudioCamera(Camera camera, FlyByCamera mover, PostProcessing post) {
        this.camera = camera;
        this.mover = mover;
        this.post = post;
        setFocalLength(DEFAULT_FOCAL_LENGTH);
    }

    public float getFocalLength() {
        return focalLength;
    }

    /** Short focal lengths (wide angle) see more; long ones (telephoto) zoom in. */
    public void setFocalLength(float millimetres) {
        focalLength = FastMath.clamp(millimetres, MIN_FOCAL_LENGTH, MAX_FOCAL_LENGTH);
        // The sensor and the lens form a triangle: half the sensor height over the focal length
        // is the tangent of half the viewing angle.
        float fovRadians = 2f * FastMath.atan(SENSOR_HEIGHT_MM / (2f * focalLength));
        // The picture's shape: the part of the window the 3D view uses, not the whole window.
        float aspect = (camera.getWidth() * (camera.getViewPortRight() - camera.getViewPortLeft()))
                / (camera.getHeight() * (camera.getViewPortTop() - camera.getViewPortBottom()));
        camera.setFrustumPerspective(fovRadians * FastMath.RAD_TO_DEG, aspect, NEAR, FAR);
        updateLens();
    }

    public float getAperture() {
        return aperture;
    }

    /** The f-number: small numbers (f/1.4) blur what is out of focus strongly, large ones (f/16) keep more sharp. */
    public void setAperture(float fNumber) {
        aperture = FastMath.clamp(fNumber, APERTURES[0], APERTURES[APERTURES.length - 1]);
        updateLens();
    }

    public float getFocusDistance() {
        return focusDistance;
    }

    /** How far away, in metres, things are sharpest. */
    public void setFocusDistance(float metres) {
        focusDistance = FastMath.clamp(metres, MIN_FOCUS_DISTANCE, MAX_FOCUS_DISTANCE);
        updateLens();
    }

    /** Focuses on {@code point}: like a lens, by its distance straight ahead, not along a slanted line. */
    public void focusOn(Vector3f point) {
        setFocusDistance(offset.set(point).subtractLocal(camera.getLocation()).dot(camera.getDirection(axis)));
    }

    /** An f-number as lenses print it: "f/8", "f/5.6". */
    public static String apertureName(float fNumber) {
        return fNumber == Math.round(fNumber)
                ? "f/" + Math.round(fNumber)
                : String.format(Locale.ROOT, "f/%.1f", fNumber);
    }

    private void updateLens() {
        post.setLens(focalLength, aperture, focusDistance);
    }

    /** Keeps the view in the space the docks leave free; edges are window shares from 0 to 1. Call again on resize. */
    public void setViewArea(float left, float right, float bottom, float top) {
        camera.setViewPort(left, right, bottom, top);
        setFocalLength(focalLength);
    }

    /** Aims the camera at a width x height export of exactly the crop; {@code heightShare} narrows the lens to match. */
    public void beginExportFrame(int width, int height, float heightShare) {
        windowWidth = camera.getWidth();
        windowHeight = camera.getHeight();
        viewArea[0] = camera.getViewPortLeft();
        viewArea[1] = camera.getViewPortRight();
        viewArea[2] = camera.getViewPortBottom();
        viewArea[3] = camera.getViewPortTop();

        camera.resize(width, height, false);
        camera.setViewPort(0f, 1f, 0f, 1f);
        float halfAngle = FastMath.atan(SENSOR_HEIGHT_MM / (2f * focalLength));
        float exportAngle = 2f * FastMath.atan(FastMath.tan(halfAngle) * heightShare);
        camera.setFrustumPerspective(exportAngle * FastMath.RAD_TO_DEG, (float) width / height, NEAR, FAR);
    }

    /** Puts the camera back to the window after an export frame. */
    public void endExportFrame() {
        camera.resize(windowWidth, windowHeight, false);
        setViewArea(viewArea[0], viewArea[1], viewArea[2], viewArea[3]);
    }

    /** Where the camera stands, for saving a scene. */
    public Vector3f getPosition() {
        return camera.getLocation().clone();
    }

    /** Which way the camera points, for saving a scene. */
    public Quaternion getRotation() {
        return camera.getRotation().clone();
    }

    /** Puts the camera where a saved scene had it. */
    public void setPose(Vector3f position, Quaternion orientation) {
        camera.setLocation(position);
        camera.setRotation(orientation);
    }

    /** The line from the camera through a screen point (window pixels, bottom-left origin), written into {@code store}. */
    public Ray rayThrough(float screenX, float screenY, Ray store) {
        screenPoint.set(screenX, screenY);
        // A screen point is a whole line of 3D points: one on the near edge of the view (0), one on the far (1).
        camera.getWorldCoordinates(screenPoint, 0f, store.getOrigin());
        camera.getWorldCoordinates(screenPoint, 1f, farPoint);
        store.getDirection().set(farPoint).subtractLocal(store.getOrigin()).normalizeLocal();
        return store;
    }

    /**
     * Where {@code world} appears in the window, written into {@code store}: x and y in pixels from the bottom
     * left, z between 0 and 1 when the point is in front of the camera.
     */
    public Vector3f screenPoint(Vector3f world, Vector3f store) {
        return camera.getScreenCoordinates(world, store);
    }

    /** How many window pixels one metre covers at {@code world}'s distance, measured side to side. */
    public float pixelsPerMetreAt(Vector3f world) {
        camera.getScreenCoordinates(world, nearScreen);
        camera.getLeft(sideways).addLocal(world);
        camera.getScreenCoordinates(sideways, farScreen);
        return FastMath.sqrt((farScreen.x - nearScreen.x) * (farScreen.x - nearScreen.x)
                + (farScreen.y - nearScreen.y) * (farScreen.y - nearScreen.y));
    }

    public boolean isLocked() {
        return locked;
    }

    /** Like a camera on a tripod: keys and mouse no longer move it, but the lens can still zoom. */
    public void setLocked(boolean locked) {
        this.locked = locked;
        mover.setEnabled(!locked);
    }

    /** Turns like a head, in radians: positive pan looks left, positive tilt up. Ignored while locked. */
    public void turn(float pan, float tilt) {
        if (locked) {
            return;
        }
        rotation.set(camera.getRotation());
        // Pan around the world's up axis so the horizon stays level.
        step.fromAngleNormalAxis(pan, Vector3f.UNIT_Y);
        step.mult(rotation, rotation);

        // Tilt around the camera's own left-right axis; turning around "left" by a negative angle looks up.
        camera.getLeft(axis);
        step.fromAngleNormalAxis(-tilt, axis);
        step.mult(rotation, rotation);
        rotation.normalizeLocal();

        // Only accept the tilt if the camera's up direction still points upwards.
        if (rotation.getRotationColumn(1, axis).y > MIN_UP_Y) {
            camera.setRotation(rotation);
        } else {
            // Keep just the pan.
            rotation.set(camera.getRotation());
            step.fromAngleNormalAxis(pan, Vector3f.UNIT_Y);
            step.mult(rotation, rotation);
            camera.setRotation(rotation);
        }
    }

    /**
     * Circles the camera round {@code target}, still looking at it, in radians: positive {@code around} moves it
     * to its own right round the target, positive {@code up} raises it over the target (never right over the
     * top). Ignored while locked.
     */
    public void orbit(Vector3f target, float around, float up) {
        if (locked) {
            return;
        }
        offset.set(camera.getLocation()).subtractLocal(target);
        float distance = Math.max(offset.length(), MIN_ORBIT_DISTANCE);
        float heading = FastMath.atan2(offset.x, offset.z) + around;
        // Never lower than just above the floor: below it the studio would be seen from underneath.
        float lowest = Math.max(-MAX_ORBIT_ELEVATION,
                FastMath.asin(FastMath.clamp((MIN_CAMERA_HEIGHT - target.y) / distance, -1f, 1f)));
        float elevation = FastMath.clamp(FastMath.asin(FastMath.clamp(offset.y / distance, -1f, 1f)) + up,
                lowest, MAX_ORBIT_ELEVATION);
        placeAround(target, distance, heading, elevation);
    }

    /**
     * Moves the camera towards {@code target} (positive {@code steps}) or away, about a tenth of the distance per
     * step. The focus moves by the same amount, so what was sharp stays sharp. Ignored while locked.
     */
    public void dolly(Vector3f target, float steps) {
        if (locked) {
            return;
        }
        offset.set(camera.getLocation()).subtractLocal(target);
        float distance = offset.length();
        float closer = FastMath.clamp(distance * FastMath.pow(DOLLY_STEP, steps), MIN_ORBIT_DISTANCE,
                MAX_FOCUS_DISTANCE);
        offset.multLocal(closer / Math.max(distance, 0.0001f)).addLocal(target);
        camera.setLocation(offset);
        camera.lookAt(target, Vector3f.UNIT_Y);
        setFocusDistance(focusDistance + closer - distance);
    }

    // Stands the camera {@code distance} from {@code target}: {@code heading} round it, {@code elevation} above it.
    private void placeAround(Vector3f target, float distance, float heading, float elevation) {
        float level = distance * FastMath.cos(elevation);
        offset.set(level * FastMath.sin(heading), distance * FastMath.sin(elevation), level * FastMath.cos(heading))
                .addLocal(target);
        camera.setLocation(offset);
        camera.lookAt(target, Vector3f.UNIT_Y);
    }
}
