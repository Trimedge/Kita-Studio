package com.kitastudio.camera;

import com.jme3.math.Quaternion;
import com.jme3.math.Vector3f;

/** A named camera bookmark: where the camera stood, where it pointed, its lens and its crop shape. */
public final class SavedView {

    private final String name;
    private final Vector3f position;
    private final Quaternion rotation;
    private final float focalLength;
    private final AspectRatio aspect;

    public SavedView(String name, Vector3f position, Quaternion rotation, float focalLength, AspectRatio aspect) {
        this.name = name;
        this.position = position.clone();
        this.rotation = rotation.clone();
        this.focalLength = focalLength;
        this.aspect = aspect;
    }

    public String getName() {
        return name;
    }

    public Vector3f getPosition() {
        return position.clone();
    }

    public Quaternion getRotation() {
        return rotation.clone();
    }

    public float getFocalLength() {
        return focalLength;
    }

    public AspectRatio getAspect() {
        return aspect;
    }
}
