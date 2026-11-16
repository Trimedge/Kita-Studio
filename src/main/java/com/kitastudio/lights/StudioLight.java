package com.kitastudio.lights;

import com.jme3.light.Light;
import com.jme3.math.Vector3f;
import com.jme3.shadow.AbstractShadowRenderer;

/**
 * One piece of lighting equipment in the studio. Other parts of the program only read it;
 * all changes go through {@link Lights}, which keeps the engine light in step.
 */
public class StudioLight {

    private final Equipment equipment;
    private final Vector3f position;
    private float stops;
    private float kelvin;

    // Engine objects stay inside the lights package.
    final Light engineLight;
    final AbstractShadowRenderer shadows;

    StudioLight(Equipment equipment, Vector3f position, float stops, float kelvin,
                Light engineLight, AbstractShadowRenderer shadows) {
        this.equipment = equipment;
        this.position = position.clone();
        this.stops = stops;
        this.kelvin = kelvin;
        this.engineLight = engineLight;
        this.shadows = shadows;
    }

    public Equipment getEquipment() {
        return equipment;
    }

    /** Power relative to the equipment's normal output, in stops. */
    public float getStops() {
        return stops;
    }

    /** Colour temperature in Kelvin. */
    public float getKelvin() {
        return kelvin;
    }

    void setStops(float stops) {
        this.stops = stops;
    }

    void setKelvin(float kelvin) {
        this.kelvin = kelvin;
    }

    // Package-private: only Lights may move the light, so the engine light is always updated too.
    Vector3f position() {
        return position;
    }
}
