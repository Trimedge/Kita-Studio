package com.kitastudio.scene;

import com.jme3.scene.Node;

/**
 * One object standing in the shot: a built-in model or one the user imported.
 * Other parts only read it; changes go through {@link Props}, which keeps the 3D object in step.
 *
 * Its place is stored in studio terms: metres left/right and front/back of the set's centre,
 * degrees turned, and its size as the length of its largest side in metres.
 */
public class Prop {

    private final String name;
    private float x;
    private float z;
    private float turn;
    private float size;

    // The engine object stays inside the scene package. The model hangs inside this holder,
    // already scaled to 1 metre and stood on the floor, so the holder alone sets place, turn and size.
    final Node holder;

    Prop(String name, Node holder) {
        this.name = name;
        this.holder = holder;
    }

    public String getName() {
        return name;
    }

    /** Metres to the right of the set's centre (negative is left), as seen from the starting camera. */
    public float getX() {
        return x;
    }

    /** Metres towards the camera from the set's centre (negative is further back). */
    public float getZ() {
        return z;
    }

    /** Degrees turned around its upright axis. */
    public float getTurn() {
        return turn;
    }

    /** Length of its largest side in metres. */
    public float getSize() {
        return size;
    }

    void setPlacement(float x, float z, float turn, float size) {
        this.x = x;
        this.z = z;
        this.turn = turn;
        this.size = size;
    }
}
