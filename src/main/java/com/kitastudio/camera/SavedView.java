package com.kitastudio.camera;

import com.jme3.math.Quaternion;
import com.jme3.math.Vector3f;
import com.kitastudio.lights.LightSettings;
import java.util.List;

/** A named camera bookmark: position, rotation, lens, crop shape and, if it has them, its own lights. */
public final class SavedView {

    private final String name;
    private final Vector3f position;
    private final Quaternion rotation;
    private final float focalLength;
    private final AspectRatio aspect;
    private final List<LightSettings> lights;

    /** Null lights: the view uses the shared lights. */
    public SavedView(String name, Vector3f position, Quaternion rotation, float focalLength, AspectRatio aspect,
                     List<LightSettings> lights) {
        this.name = name;
        this.position = position.clone();
        this.rotation = rotation.clone();
        this.focalLength = focalLength;
        this.aspect = aspect;
        this.lights = lights == null ? null : List.copyOf(lights);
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

    /** Null when the view uses the shared lights. */
    public List<LightSettings> getLights() {
        return lights;
    }
}
