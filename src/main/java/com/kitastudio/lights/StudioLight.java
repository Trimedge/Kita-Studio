package com.kitastudio.lights;

import com.jme3.light.Light;
import com.jme3.math.ColorRGBA;
import com.jme3.scene.Geometry;
import com.jme3.shadow.AbstractShadowFilter;

/**
 * One piece of lighting equipment in the studio. Other parts of the program only read it;
 * all changes go through {@link Lights}, which keeps the engine light in step.
 *
 * Its place is stored the way a photographer describes it: an angle around the subject,
 * a height above the floor, and a distance from the subject.
 */
public class StudioLight {

    private final Equipment equipment;
    // Given once when the light is added, so it keeps its name when the list is rearranged.
    private final String name;
    private final boolean castsShadows;
    private float angle;
    private float height;
    private float distance;
    private float stops;
    private float kelvin;
    private float size;

    // Engine objects stay inside the lights package. The shadow is replaced when the quality changes,
    // because the size of a shadow picture can only be chosen when it is created.
    final Light engineLight;
    AbstractShadowFilter<?> shadow;
    // The shape that shows the light in the 3D view (see LightMarker), and its own colour object,
    // changed in place when the Kelvin changes so dragging the slider makes no new objects.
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

    /** The name shown in the scene list, such as "Softbox 2". */
    public String getName() {
        return name;
    }

    /** Whether this light throws shadows; fill lights in setups usually do not. */
    public boolean castsShadows() {
        return castsShadows;
    }

    /** Degrees around the subject as seen from above: 0 is beside the camera, negative is camera-left. */
    public float getAngle() {
        return angle;
    }

    /** Metres above the floor. */
    public float getHeight() {
        return height;
    }

    /** Metres from the subject, measured along the floor. */
    public float getDistance() {
        return distance;
    }

    /** Power relative to the equipment's normal output, in stops. */
    public float getStops() {
        return stops;
    }

    /** Colour temperature in Kelvin. */
    public float getKelvin() {
        return kelvin;
    }

    /** Softbox size in metres, or spotlight beam angle in degrees; unused for bulbs and the sun. */
    public float getSize() {
        return size;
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
}
