package com.kitastudio.lights;

import com.jme3.light.Light;
import com.jme3.math.ColorRGBA;
import com.jme3.scene.Geometry;
import com.jme3.shadow.AbstractShadowFilter;

/** One light in the studio; others only read it, and changes go through {@link Lights}. */
public class StudioLight {

    private final Equipment equipment;
    // Fixed at add time, so it survives rearranging.
    private final String name;
    private final boolean castsShadows;
    private float angle;
    private float height;
    private float distance;
    private float stops;
    private float kelvin;
    private float size;
    private ReflectorSurface surface = ReflectorSurface.WHITE;
    // The inspector still edits locked lights.
    private boolean locked;

    // The shadow is replaced on quality change: a shadow map's size is fixed at creation.
    final Light engineLight;
    AbstractShadowFilter<?> shadow;
    // Colour changed in place so dragging the Kelvin slider makes no new objects.
    Geometry marker;
    final ColorRGBA markerColour = new ColorRGBA();

    StudioLight(Equipment equipment, String name, boolean castsShadows, float stops, float kelvin,
                Light engineLight) {
        this.equipment = equipment;
        this.name = name;
        this.castsShadows = castsShadows;
        this.stops = stops;
        this.kelvin = kelvin;
        this.engineLight = engineLight;
        this.size = equipment.getDefaultSize();
    }

    public Equipment getEquipment() {
        return equipment;
    }

    public String getName() {
        return name;
    }

    public boolean castsShadows() {
        return castsShadows;
    }

    /** 0 is beside the camera, negative is camera-left. */
    public float getAngle() {
        return angle;
    }

    public float getHeight() {
        return height;
    }

    /** Measured along the floor. */
    public float getDistance() {
        return distance;
    }

    public float getStops() {
        return stops;
    }

    public float getKelvin() {
        return kelvin;
    }

    /** Metres for softbox/reflector, beam degrees for a spotlight. */
    public float getSize() {
        return size;
    }

    public ReflectorSurface getSurface() {
        return surface;
    }

    public boolean isLocked() {
        return locked;
    }

    void setPlacement(float angle, float height, float distance) {
        this.angle = angle;
        this.height = height;
        this.distance = distance;
    }

    void setStops(float stops) {
        this.stops = stops;
    }

    void setKelvin(float kelvin) {
        this.kelvin = kelvin;
    }

    void setSize(float size) {
        this.size = size;
    }

    void setSurface(ReflectorSurface surface) {
        this.surface = surface;
    }

    void setLocked(boolean locked) {
        this.locked = locked;
    }
}
