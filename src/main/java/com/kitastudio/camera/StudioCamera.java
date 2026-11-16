package com.kitastudio.camera;

import com.jme3.input.FlyByCamera;
import com.jme3.math.FastMath;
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

    private final Camera camera;
    private final FlyByCamera mover;
    private float focalLength;
    private boolean locked;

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
        float aspect = (float) camera.getWidth() / camera.getHeight();
        camera.setFrustumPerspective(fovRadians * FastMath.RAD_TO_DEG, aspect, NEAR, FAR);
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
}
