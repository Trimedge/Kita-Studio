package com.kitastudio.ui;

import com.jme3.input.InputManager;
import com.jme3.input.KeyInput;
import com.jme3.input.controls.AnalogListener;
import com.jme3.input.controls.KeyTrigger;
import com.kitastudio.lights.KeyLight;

/**
 * Moves the key light with the keyboard: J/L left and right, I/K away and closer, U/O up and down.
 * These keys are free; the fly camera already uses W, A, S, D, Q and Z.
 */
public class LightKeyControls implements AnalogListener {

    // World units per second while a key is held.
    private static final float SPEED = 3f;

    private static final String LEFT = "LightLeft";
    private static final String RIGHT = "LightRight";
    private static final String AWAY = "LightAway";
    private static final String CLOSER = "LightCloser";
    private static final String UP = "LightUp";
    private static final String DOWN = "LightDown";

    private final KeyLight light;

    public LightKeyControls(InputManager inputManager, KeyLight light) {
        this.light = light;
        inputManager.addMapping(LEFT, new KeyTrigger(KeyInput.KEY_J));
        inputManager.addMapping(RIGHT, new KeyTrigger(KeyInput.KEY_L));
        inputManager.addMapping(AWAY, new KeyTrigger(KeyInput.KEY_I));
        inputManager.addMapping(CLOSER, new KeyTrigger(KeyInput.KEY_K));
        inputManager.addMapping(UP, new KeyTrigger(KeyInput.KEY_U));
        inputManager.addMapping(DOWN, new KeyTrigger(KeyInput.KEY_O));
        inputManager.addListener(this, LEFT, RIGHT, AWAY, CLOSER, UP, DOWN);
    }

    /** Called every frame while a key is held; for keys, value is the frame time in seconds. */
    @Override
    public void onAnalog(String name, float value, float tpf) {
        float step = SPEED * value;
        switch (name) {
            case LEFT -> light.move(-step, 0, 0);
            case RIGHT -> light.move(step, 0, 0);
            case AWAY -> light.move(0, 0, -step);
            case CLOSER -> light.move(0, 0, step);
            case UP -> light.move(0, step, 0);
            case DOWN -> light.move(0, -step, 0);
            default -> { }
        }
    }
}
