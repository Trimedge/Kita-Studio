package com.kitastudio.ui;

import com.jme3.app.Application;
import com.jme3.app.state.BaseAppState;
import com.jme3.input.CameraInput;
import com.jme3.input.InputManager;
import com.jme3.input.KeyInput;
import com.jme3.input.controls.AnalogListener;
import com.jme3.input.controls.KeyTrigger;
import com.jme3.input.MouseInput;
import com.jme3.input.controls.MouseButtonTrigger;
import com.jme3.math.FastMath;
import com.kitastudio.camera.StudioCamera;

/**
 * Camera keys for the studio. The engine's fly camera keeps W A S D (move) and Q Z (up and down),
 * and dragging with the right mouse button looks around; the left button is for picking and dragging
 * objects and lights (see {@link ViewDragging}). The arrow keys look around too.
 *
 * The fly camera's own arrow-key look only works while a mouse button is held, because the studio
 * keeps the mouse pointer free for the panel; so the arrows are handled here instead.
 * The mouse wheel no longer zooms, because zoom belongs to the focal length.
 *
 * The fly camera registers its inputs when its own app state starts, which is after simpleInitApp,
 * so this has to be an app state attached after it, not plain code in simpleInitApp.
 */
public class CameraKeys extends BaseAppState implements AnalogListener {

    private static final float TURN_SPEED = 80f * FastMath.DEG_TO_RAD;

    private static final String LOOK_LEFT = "LookLeft";
    private static final String LOOK_RIGHT = "LookRight";
    private static final String LOOK_UP = "LookUp";
    private static final String LOOK_DOWN = "LookDown";

    private final StudioCamera camera;

    public CameraKeys(StudioCamera camera) {
        this.camera = camera;
    }

    @Override
    protected void initialize(Application app) {
        InputManager input = app.getInputManager();
        // Zooming would change the field of view behind the focal length slider's back.
        input.deleteMapping(CameraInput.FLYCAM_ZOOMIN);
        input.deleteMapping(CameraInput.FLYCAM_ZOOMOUT);

        // Look around with the right button instead of the left, which belongs to the objects.
        input.deleteTrigger(CameraInput.FLYCAM_ROTATEDRAG, new MouseButtonTrigger(MouseInput.BUTTON_LEFT));
        input.addMapping(CameraInput.FLYCAM_ROTATEDRAG, new MouseButtonTrigger(MouseInput.BUTTON_RIGHT));

        takeKey(input, KeyInput.KEY_LEFT, CameraInput.FLYCAM_LEFT, LOOK_LEFT);
        takeKey(input, KeyInput.KEY_RIGHT, CameraInput.FLYCAM_RIGHT, LOOK_RIGHT);
        takeKey(input, KeyInput.KEY_UP, CameraInput.FLYCAM_UP, LOOK_UP);
        takeKey(input, KeyInput.KEY_DOWN, CameraInput.FLYCAM_DOWN, LOOK_DOWN);
        input.addListener(this, LOOK_LEFT, LOOK_RIGHT, LOOK_UP, LOOK_DOWN);
    }

    // Takes an arrow key away from the fly camera and gives it to our own look action.
    private static void takeKey(InputManager input, int key, String flyCamAction, String ourAction) {
        KeyTrigger trigger = new KeyTrigger(key);
        input.deleteTrigger(flyCamAction, trigger);
        input.addMapping(ourAction, trigger);
    }

    /** Called every frame while an arrow key is held; for keys, value is the frame time in seconds. */
    @Override
    public void onAnalog(String name, float value, float tpf) {
        float angle = TURN_SPEED * value;
        switch (name) {
            case LOOK_LEFT -> camera.turn(angle, 0);
            case LOOK_RIGHT -> camera.turn(-angle, 0);
            case LOOK_UP -> camera.turn(0, angle);
            case LOOK_DOWN -> camera.turn(0, -angle);
            default -> { }
        }
    }

    @Override
    protected void cleanup(Application app) {
        // The mappings are left as they are when the studio closes.
    }

    @Override
    protected void onEnable() {
        // Nothing to switch on.
    }

    @Override
    protected void onDisable() {
        // Nothing to switch off; locking is done through StudioCamera.
    }
}
