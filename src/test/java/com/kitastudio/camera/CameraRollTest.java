package com.kitastudio.camera;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.jme3.math.FastMath;
import com.jme3.math.Vector3f;
import com.jme3.renderer.Camera;
import org.junit.jupiter.api.Test;

class CameraRollTest {

    private final CameraRoll roll = new CameraRoll();

    private static Camera cameraLookingAt(float y) {
        Camera camera = new Camera(100, 100);
        camera.lookAt(new Vector3f(0, y, 10), Vector3f.UNIT_Y);
        return camera;
    }

    @Test
    void levelCameraHasNoRollEvenWhenPitched() {
        assertEquals(0f, roll.of(cameraLookingAt(0)), 1e-4f);
        assertEquals(0f, roll.of(cameraLookingAt(-5)), 1e-4f);
    }

    @Test
    void positiveRollTipsTheTopOfThePictureToTheRight() {
        Camera camera = cameraLookingAt(0);
        Vector3f right = camera.getLeft().negate();
        roll.turn(camera, FastMath.HALF_PI);
        assertEquals(FastMath.HALF_PI, roll.of(camera), 1e-4f);
        assertEquals(1f, camera.getUp().dot(right), 1e-4f);
    }

    @Test
    void rollIsMeasuredAndUndoneAroundTheLensAxis() {
        Camera camera = cameraLookingAt(-5);
        Vector3f direction = camera.getDirection().clone();
        roll.turn(camera, -0.5f);
        assertEquals(-0.5f, roll.of(camera), 1e-4f);
        roll.turn(camera, 0.5f);
        assertEquals(0f, roll.of(camera), 1e-4f);
        assertEquals(0f, camera.getDirection().distance(direction), 1e-4f);
    }
}
