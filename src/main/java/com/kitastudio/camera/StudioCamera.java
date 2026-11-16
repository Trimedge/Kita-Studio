package com.kitastudio.camera;

import com.jme3.input.FlyByCamera;
import com.jme3.math.FastMath;
import com.jme3.math.Quaternion;
import com.jme3.math.Ray;
import com.jme3.math.Vector2f;
import com.jme3.math.Vector3f;
import com.jme3.renderer.Camera;

/**
 * The virtual camera, set in photography terms. Converts focal length in millimetres
 * into the engine's field of view (AGENTS.md rule 2), and can be locked once the shot is framed.
 */
public class StudioCamera {

    public static final float MIN_FOCAL_LENGTH = 14f;
    public static final float MAX_FOCAL_LENGTH = 200f;
    public static final float DEFAULT_FOCAL_LENGTH = 50f;

    // A full-frame sensor is 36 x 24 mm; the engine's field of view is measured vertically, so use 24.
    private static final float SENSOR_HEIGHT_MM = 24f;
    private static final float NEAR = 0.1f;
    private static final float FAR = 1000f;
    // Stop tilting just before straight up or down, where left and right would flip over.
    private static final float MIN_UP_Y = 0.05f;

    private final Camera camera;
    private final FlyByCamera mover;
    private float focalLength;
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

    public StudioCamera(Camera camera, FlyByCamera mover) {
        this.camera = camera;
        this.mover = mover;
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
    }

    /**
     * Keeps the 3D view inside the space the docks and bars leave free. Each edge is a share of the
     * window from 0 to 1 (left/right across, bottom/top up). The picture is reshaped so nothing looks
     * stretched; call again after the window changes size.
     */
    public void setViewArea(float left, float right, float bottom, float top) {
        camera.setViewPort(left, right, bottom, top);
        setFocalLength(focalLength);
    }

    /**
     * Points the camera at a {@code width} x {@code height} picture for one export frame, showing exactly
     * what the crop shows in the view. {@code heightShare} is the crop's height as a share of the view's
     * height: a crop shorter than the view sees a narrower slice, so the lens is narrowed to match.
     */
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

    /**
     * The line from the camera through a point on the screen (in window pixels, from the bottom left),
     * written into {@code store}: everything under the mouse lies along it.
     */
    public Ray rayThrough(float screenX, float screenY, Ray store) {
        screenPoint.set(screenX, screenY);
        // A screen point is a whole line of 3D points: one on the near edge of the view (0), one on the far (1).
        camera.getWorldCoordinates(screenPoint, 0f, store.getOrigin());
        camera.getWorldCoordinates(screenPoint, 1f, farPoint);
        store.getDirection().set(farPoint).subtractLocal(store.getOrigin()).normalizeLocal();
        return store;
    }

    public boolean isLocked() {
        return locked;
    }

    /**
     * A locked camera stays where it is, like a camera on a tripod: the keys and mouse no longer move
     * or turn it. Focal length can still change, just as you can zoom a lens on a tripod.
     */
    public void setLocked(boolean locked) {
        this.locked = locked;
        mover.setEnabled(!locked);
    }

    /**
     * Turns the camera like a head: positive pan looks left, positive tilt looks up. Angles in radians.
     * Does nothing while the camera is locked.
     */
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
}
