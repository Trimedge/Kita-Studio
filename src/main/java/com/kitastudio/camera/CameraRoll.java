package com.kitastudio.camera;

import com.jme3.math.FastMath;
import com.jme3.math.Quaternion;
import com.jme3.math.Vector3f;
import com.jme3.renderer.Camera;

/** Tilt of the camera around its lens axis, read from its orientation. Scratch objects are reused (AGENTS.md rule 3). */
final class CameraRoll {

    private static final float DEGENERATE = 1e-6f;

    private final Vector3f forward = new Vector3f();
    private final Vector3f up = new Vector3f();
    private final Vector3f levelUp = new Vector3f();
    private final Vector3f levelRight = new Vector3f();
    private final Quaternion step = new Quaternion();
    private final Quaternion result = new Quaternion();

    /** Radians; 0 when the horizon is level, positive when the camera is turned clockwise as seen through the lens. */
    float of(Camera camera) {
        camera.getDirection(forward);
        camera.getUp(up);
        float lift = forward.y;
        // World up with its part along the lens taken out: where "up" would be on a level camera.
        levelUp.set(-forward.x * lift, 1f - forward.y * lift, -forward.z * lift);
        if (levelUp.lengthSquared() < DEGENERATE) {
            return 0f;
        }
        levelUp.normalizeLocal();
        forward.cross(levelUp, levelRight);
        return FastMath.atan2(up.dot(levelRight), up.dot(levelUp));
    }

    /** Turns the camera around its lens axis; positive is clockwise as seen through the lens. */
    void turn(Camera camera, float radians) {
        step.fromAngleNormalAxis(radians, camera.getDirection(forward));
        step.mult(camera.getRotation(), result);
        camera.setRotation(result.normalizeLocal());
    }
}
