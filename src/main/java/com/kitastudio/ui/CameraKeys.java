package com.kitastudio.ui;

import com.jme3.app.Application;
import com.jme3.app.state.BaseAppState;
import com.jme3.input.CameraInput;
import com.jme3.input.InputManager;
import com.jme3.input.KeyInput;
import com.jme3.input.controls.KeyTrigger;

/**
 * Adjusts the engine's fly camera keys for the studio: the arrow keys move the camera like W, A, S, D
 * instead of turning it, and the mouse wheel no longer zooms, because zoom belongs to the focal length.
 *
 * The fly camera registers its keys when its own app state starts, which is after simpleInitApp,
 * so this has to be an app state attached after it, not plain code in simpleInitApp.
 */
public class CameraKeys extends BaseAppState {

    @Override
    protected void initialize(Application app) {
        InputManager input = app.getInputManager();
        moveKey(input, KeyInput.KEY_LEFT, CameraInput.FLYCAM_LEFT, CameraInput.FLYCAM_STRAFELEFT);
        moveKey(input, KeyInput.KEY_RIGHT, CameraInput.FLYCAM_RIGHT, CameraInput.FLYCAM_STRAFERIGHT);
        moveKey(input, KeyInput.KEY_UP, CameraInput.FLYCAM_UP, CameraInput.FLYCAM_FORWARD);
        moveKey(input, KeyInput.KEY_DOWN, CameraInput.FLYCAM_DOWN, CameraInput.FLYCAM_BACKWARD);
        // Zooming would change the field of view behind the focal length slider's back.
        input.deleteMapping(CameraInput.FLYCAM_ZOOMIN);
        input.deleteMapping(CameraInput.FLYCAM_ZOOMOUT);
    }

    // Takes a key away from one fly camera action and gives it to another.
    private static void moveKey(InputManager input, int key, String fromAction, String toAction) {
        KeyTrigger trigger = new KeyTrigger(key);
        input.deleteTrigger(fromAction, trigger);
        input.addMapping(toAction, trigger);
    }

    @Override
    protected void cleanup(Application app) {
        // The mappings are left as they are when the studio closes.
    }

    @Override
    protected void onEnable() {
        // Nothing to switch on; the fly camera does the moving.
    }

    @Override
    protected void onDisable() {
        // Nothing to switch off; locking is done through StudioCamera.
    }
}
