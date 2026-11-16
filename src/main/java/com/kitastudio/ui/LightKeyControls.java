package com.kitastudio.ui;

import com.jme3.input.InputManager;
import com.jme3.input.KeyInput;
import com.jme3.input.controls.AnalogListener;
import com.jme3.input.controls.KeyTrigger;
import com.kitastudio.lights.Lights;
import com.kitastudio.lights.StudioLight;
import java.util.function.Supplier;

/**
 * Moves the selected light around the subject with the keyboard, like walking a light stand around:
 * J/L circle left and right, I/K step closer and farther, U/O raise and lower.
 * The camera uses W, A, S, D, the arrow keys, Q and Z, so these do not clash.
 */
public class LightKeyControls implements AnalogListener {

    // How fast each key changes the light while held, per second.
    private static final float DEGREES_PER_SECOND = 60f;
    private static final float METRES_PER_SECOND = 2f;

    private static final String LEFT = "LightLeft";
    private static final String RIGHT = "LightRight";
    private static final String CLOSER = "LightCloser";
    private static final String FARTHER = "LightFarther";
    private static final String UP = "LightUp";
    private static final String DOWN = "LightDown";

    private final Lights lights;
    private final Supplier<StudioLight> selected;

    public LightKeyControls(InputManager inputManager, Lights lights, Supplier<StudioLight> selected) {
        this.lights = lights;
        this.selected = selected;
        inputManager.addMapping(LEFT, new KeyTrigger(KeyInput.KEY_J));
        inputManager.addMapping(RIGHT, new KeyTrigger(KeyInput.KEY_L));
        inputManager.addMapping(CLOSER, new KeyTrigger(KeyInput.KEY_I));
        inputManager.addMapping(FARTHER, new KeyTrigger(KeyInput.KEY_K));
        inputManager.addMapping(UP, new KeyTrigger(KeyInput.KEY_U));
        inputManager.addMapping(DOWN, new KeyTrigger(KeyInput.KEY_O));
        inputManager.addListener(this, LEFT, RIGHT, CLOSER, FARTHER, UP, DOWN);
    }

    /** Called every frame while a key is held; for keys, value is the frame time in seconds. */
    @Override
    public void onAnalog(String name, float value, float tpf) {
        StudioLight light = selected.get();
        if (light == null) {
            return;
        }
        float turn = DEGREES_PER_SECOND * value;
        float step = METRES_PER_SECOND * value;
        switch (name) {
            case LEFT -> lights.nudge(light, -turn, 0, 0);
            case RIGHT -> lights.nudge(light, turn, 0, 0);
            case CLOSER -> lights.nudge(light, 0, 0, -step);
            case FARTHER -> lights.nudge(light, 0, 0, step);
            case UP -> lights.nudge(light, 0, step, 0);
            case DOWN -> lights.nudge(light, 0, -step, 0);
            default -> { }
        }
    }
}
