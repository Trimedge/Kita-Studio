package com.kitastudio.camera;

import com.jme3.input.FlyByCamera;
import com.jme3.math.FastMath;
import com.jme3.math.Quaternion;
import com.jme3.math.Ray;
import com.jme3.math.Vector2f;
import com.jme3.math.Vector3f;
import com.jme3.renderer.Camera;
import java.util.Locale;

/** The virtual camera in photography terms (AGENTS.md rule 2); can be locked once the shot is framed. */
public class StudioCamera {

    public static final float MIN_FOCAL_LENGTH = 14f;
    public static final float MAX_FOCAL_LENGTH = 200f;
    public static final float DEFAULT_FOCAL_LENGTH = 50f;
    /** Third stops, as printed on real lenses. */
    public static final float[] APERTURES = {1.4f, 1.6f, 1.8f, 2f, 2.2f, 2.5f, 2.8f, 3.2f, 3.5f, 4f, 4.5f, 5f,
        5.6f, 6.3f, 7.1f, 8f, 9f, 10f, 11f, 13f, 14f, 16f, 18f, 20f, 22f};
    public static final float DEFAULT_APERTURE = 8f;
    // In metres.
    public static final float MIN_FOCUS_DISTANCE = 0.3f;
    public static final float MAX_FOCUS_DISTANCE = 50f;
    public static final float DEFAULT_FOCUS_DISTANCE = 9f;

    // Full-frame 36 x 24 mm; the engine's field of view is vertical, so 24.
    private static final float SENSOR_HEIGHT_MM = 24f;
    private static final float NEAR = 0.1f;
    private static final float FAR = 1000f;
    // Just short of straight up or down, where left and right would flip.
    private static final float MIN_UP_Y = 0.05f;
    // About 85 degrees, short of where the view flips; each dolly wheel step keeps 90 % of the distance.
    private static final float MIN_ORBIT_DISTANCE = 0.3f;
    private static final float MAX_ORBIT_ELEVATION = 1.48f;
    private static final float DOLLY_STEP = 0.9f;
    private static final float MIN_CAMERA_HEIGHT = 0.05f;
    // Below this a camera counts as level, so tiny float errors never trigger the roll handling.
    private static final float LEVEL_TOLERANCE = 1e-4f;

    private final Camera camera;
    private final FlyByCamera mover;
    private final PostProcessing post;
    private float focalLength;
    private float aperture = DEFAULT_APERTURE;
    private float focusDistance = DEFAULT_FOCUS_DISTANCE;
    private boolean locked;
    // Flat view is parallel (orthographic); the frustum is sized to match perspective at the focus distance.
    private boolean flat;
    private float horizontalHalfTan;
    // Saved before an export frame, put back afterwards.
    private int windowWidth;
    private int windowHeight;
    private final float[] viewArea = new float[4];

    // Reused: turn() runs every frame while an arrow key is held.
    private final Quaternion rotation = new Quaternion();
    private final Quaternion step = new Quaternion();
    private final Vector3f axis = new Vector3f();
    private final CameraRoll tilt = new CameraRoll();
    // Reused: rayThrough() runs on every mouse move while dragging.
    private final Vector2f screenPoint = new Vector2f();
    private final Vector3f farPoint = new Vector3f();
    private final Vector3f offset = new Vector3f();
    // Reused: the projection helpers run every frame while the gizmo shows.
    private final Vector3f sideways = new Vector3f();
    private final Vector3f nearScreen = new Vector3f();
    private final Vector3f farScreen = new Vector3f();

    public StudioCamera(Camera camera, FlyByCamera mover, PostProcessing post) {
        this.camera = camera;
        this.mover = mover;
        this.post = post;
        setFocalLength(DEFAULT_FOCAL_LENGTH);
    }

    public float getFocalLength() {
        return focalLength;
    }

    public void setFocalLength(float millimetres) {
        focalLength = FastMath.clamp(millimetres, MIN_FOCAL_LENGTH, MAX_FOCAL_LENGTH);
        refreshProjection();
        updateLens();
    }

    public boolean isFlat() {
        return flat;
    }

    /** Parallel projection: things keep their size at any distance. Not blocked by the tripod lock. */
    public void setFlat(boolean flat) {
        this.flat = flat;
        post.setFlat(flat);
        refreshProjection();
    }

    // tan(half angle) = half sensor height / focal length.
    private float halfSensorTan() {
        return SENSOR_HEIGHT_MM / (2f * focalLength);
    }

    /** The 3D view's part of the window decides the shape. A NaN shape (no window yet) is ignored. */
    private void refreshProjection() {
        float aspect = (camera.getWidth() * (camera.getViewPortRight() - camera.getViewPortLeft()))
                / (camera.getHeight() * (camera.getViewPortTop() - camera.getViewPortBottom()));
        if (Float.isNaN(aspect) || Float.isInfinite(aspect)) {
            return;
        }
        horizontalHalfTan = halfSensorTan() * aspect;
        applyProjection(aspect, 1f);
    }

    /** {@code heightShare} narrows the lens to a crop. */
    private void applyProjection(float aspect, float heightShare) {
        float halfTan = halfSensorTan() * heightShare;
        if (flat) {
            float halfHeight = focusDistance * halfTan;
            float halfWidth = halfHeight * aspect;
            camera.setParallelProjection(true);
            camera.setFrustum(NEAR, FAR, -halfWidth, halfWidth, halfHeight, -halfHeight);
        } else {
            camera.setParallelProjection(false);
            camera.setFrustumPerspective(2f * FastMath.atan(halfTan) * FastMath.RAD_TO_DEG, aspect, NEAR, FAR);
        }
    }

    public float getAperture() {
        return aperture;
    }

    public void setAperture(float fNumber) {
        aperture = FastMath.clamp(fNumber, APERTURES[0], APERTURES[APERTURES.length - 1]);
        updateLens();
    }

    public float getFocusDistance() {
        return focusDistance;
    }

    /** In metres. */
    public void setFocusDistance(float metres) {
        focusDistance = FastMath.clamp(metres, MIN_FOCUS_DISTANCE, MAX_FOCUS_DISTANCE);
        // In flat view the focus distance is the zoom.
        if (flat) {
            refreshProjection();
        }
        updateLens();
    }

    /** By distance straight ahead, as a lens focuses, not along a slanted line. */
    public void focusOn(Vector3f point) {
        setFocusDistance(offset.set(point).subtractLocal(camera.getLocation()).dot(camera.getDirection(axis)));
    }

    public static String apertureName(float fNumber) {
        return fNumber == Math.round(fNumber)
                ? "f/" + Math.round(fNumber)
                : String.format(Locale.ROOT, "f/%.1f", fNumber);
    }

    private void updateLens() {
        post.setLens(focalLength, aperture, focusDistance);
    }

    /** Edges are window shares from 0 to 1. Call again on resize. */
    public void setViewArea(float left, float right, float bottom, float top) {
        camera.setViewPort(left, right, bottom, top);
        setFocalLength(focalLength);
    }

    /** {@code heightShare} narrows the lens to match the crop. */
    public void beginExportFrame(int width, int height, float heightShare) {
        windowWidth = camera.getWidth();
        windowHeight = camera.getHeight();
        viewArea[0] = camera.getViewPortLeft();
        viewArea[1] = camera.getViewPortRight();
        viewArea[2] = camera.getViewPortBottom();
        viewArea[3] = camera.getViewPortTop();

        camera.resize(width, height, false);
        camera.setViewPort(0f, 1f, 0f, 1f);
        applyProjection((float) width / height, heightShare);
    }

    public void endExportFrame() {
        camera.resize(windowWidth, windowHeight, false);
        setViewArea(viewArea[0], viewArea[1], viewArea[2], viewArea[3]);
    }

    public Vector3f getPosition() {
        return camera.getLocation().clone();
    }

    public Vector3f getPosition(Vector3f store) {
        return store.set(camera.getLocation());
    }

    /** Which way the lens points, as a unit vector. */
    public Vector3f getDirection(Vector3f store) {
        return camera.getDirection(store);
    }

    /** Degrees the picture takes in side to side; {@code widthShare} is the crop's share of the view's width. */
    public float getHorizontalAngle(float widthShare) {
        return 2f * FastMath.atan(horizontalHalfTan * widthShare) * FastMath.RAD_TO_DEG;
    }

    public Quaternion getRotation() {
        return camera.getRotation().clone();
    }

    public void setPose(Vector3f position, Quaternion orientation) {
        camera.setLocation(position);
        camera.setRotation(orientation);
    }

    /** Screen point in window pixels, bottom-left origin. */
    public Ray rayThrough(float screenX, float screenY, Ray store) {
        screenPoint.set(screenX, screenY);
        camera.getWorldCoordinates(screenPoint, 0f, store.getOrigin());
        camera.getWorldCoordinates(screenPoint, 1f, farPoint);
        store.getDirection().set(farPoint).subtractLocal(store.getOrigin()).normalizeLocal();
        return store;
    }

    /** x and y in pixels from the bottom left; z between 0 and 1 when in front of the camera. */
    public Vector3f screenPoint(Vector3f world, Vector3f store) {
        return camera.getScreenCoordinates(world, store);
    }

    /** Measured side to side. */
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

    /** Keys and mouse no longer move it, but the lens can still zoom. */
    public void setLocked(boolean locked) {
        this.locked = locked;
        mover.setEnabled(!locked);
    }

    /** Radians; positive is clockwise as seen through the lens. */
    public float getRoll() {
        return tilt.of(camera);
    }

    /** Radians: positive tilts the camera right (clockwise through the lens). Ignored while locked. */
    public void roll(float radians) {
        if (!locked) {
            tilt.turn(camera, radians);
        }
    }

    /** Puts the horizon level again. Ignored while locked. */
    public void levelHorizon() {
        if (!locked) {
            tilt.turn(camera, -tilt.of(camera));
        }
    }

    /** Radians: positive pan looks left, positive lookUp looks up. Ignored while locked. */
    public void turn(float pan, float lookUp) {
        if (locked) {
            return;
        }
        // Pan and tilt assume a level horizon: take the roll off, turn, put it back.
        float roll = tilt.of(camera);
        boolean rolled = Math.abs(roll) > LEVEL_TOLERANCE;
        if (rolled) {
            tilt.turn(camera, -roll);
        }
        rotation.set(camera.getRotation());
        // Around world up so the horizon stays level.
        step.fromAngleNormalAxis(pan, Vector3f.UNIT_Y);
        step.mult(rotation, rotation);

        // Turning around the panned view's "left" by a negative angle looks up, and keeps the horizon level.
        rotation.getRotationColumn(0, axis);
        step.fromAngleNormalAxis(-lookUp, axis);
        step.mult(rotation, rotation);
        rotation.normalizeLocal();

        if (rotation.getRotationColumn(1, axis).y > MIN_UP_Y) {
            camera.setRotation(rotation);
        } else {
            rotation.set(camera.getRotation());
            step.fromAngleNormalAxis(pan, Vector3f.UNIT_Y);
            step.mult(rotation, rotation);
            camera.setRotation(rotation);
        }
        if (rolled) {
            tilt.turn(camera, roll);
        }
    }

    /** Radians: positive {@code around} moves right, positive {@code up} raises it. Ignored while locked. */
    public void orbit(Vector3f target, float around, float up) {
        if (locked) {
            return;
        }
        float roll = tilt.of(camera);
        offset.set(camera.getLocation()).subtractLocal(target);
        float distance = Math.max(offset.length(), MIN_ORBIT_DISTANCE);
        float heading = FastMath.atan2(offset.x, offset.z) + around;
        // Below the floor the studio would be seen from underneath.
        float lowest = Math.max(-MAX_ORBIT_ELEVATION,
                FastMath.asin(FastMath.clamp((MIN_CAMERA_HEIGHT - target.y) / distance, -1f, 1f)));
        float elevation = FastMath.clamp(FastMath.asin(FastMath.clamp(offset.y / distance, -1f, 1f)) + up,
                lowest, MAX_ORBIT_ELEVATION);
        placeAround(target, distance, heading, elevation, roll);
    }

    /** The focus moves by the same amount, so what was sharp stays sharp. Ignored while locked. */
    public void dolly(Vector3f target, float steps) {
        if (locked) {
            return;
        }
        float roll = tilt.of(camera);
        offset.set(camera.getLocation()).subtractLocal(target);
        float distance = offset.length();
        float closer = FastMath.clamp(distance * FastMath.pow(DOLLY_STEP, steps), MIN_ORBIT_DISTANCE,
                MAX_FOCUS_DISTANCE);
        offset.multLocal(closer / Math.max(distance, 0.0001f)).addLocal(target);
        camera.setLocation(offset);
        lookAtKeepingRoll(target, roll);
        setFocusDistance(focusDistance + closer - distance);
    }

    private void placeAround(Vector3f target, float distance, float heading, float elevation, float roll) {
        float level = distance * FastMath.cos(elevation);
        offset.set(level * FastMath.sin(heading), distance * FastMath.sin(elevation), level * FastMath.cos(heading))
                .addLocal(target);
        camera.setLocation(offset);
        lookAtKeepingRoll(target, roll);
    }

    // lookAt with world up resets the roll.
    private void lookAtKeepingRoll(Vector3f target, float roll) {
        camera.lookAt(target, Vector3f.UNIT_Y);
        if (Math.abs(roll) > LEVEL_TOLERANCE) {
            tilt.turn(camera, roll);
        }
    }
}
