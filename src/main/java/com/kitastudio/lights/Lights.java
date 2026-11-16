package com.kitastudio.lights;

import com.jme3.asset.AssetManager;
import com.jme3.light.DirectionalLight;
import com.jme3.light.Light;
import com.jme3.light.SpotLight;
import com.jme3.math.ColorRGBA;
import com.jme3.math.FastMath;
import com.jme3.math.Vector3f;
import com.jme3.renderer.ViewPort;
import com.jme3.scene.Node;
import com.jme3.shadow.AbstractShadowRenderer;
import com.jme3.shadow.DirectionalLightShadowRenderer;
import com.jme3.shadow.EdgeFilteringMode;
import com.jme3.shadow.SpotLightShadowRenderer;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * All the lights in the studio. The interface talks to this class in photography terms
 * (equipment, stops, Kelvin, angle, height, distance) and it translates that into engine lights and shadows.
 */
public class Lights {

    public static final float DAYLIGHT_KELVIN = 5500f;
    public static final float MIN_HEIGHT = 0.2f;
    public static final float MAX_HEIGHT = 6f;
    public static final float MIN_DISTANCE = 0.5f;
    public static final float MAX_DISTANCE = 10f;

    // Shadow map size in pixels: bigger is sharper but slower.
    // Kept in one place so the Low / Medium / High quality setting can change it later.
    private static final int SHADOW_MAP_SIZE = 2048;
    private static final int SUN_SHADOW_SPLITS = 3;

    private final AssetManager assetManager;
    private final Node scene;
    private final ViewPort viewPort;
    private final Vector3f subject;
    private final List<StudioLight> lights = new ArrayList<>();

    // Reused whenever a light moves or changes, so holding a key or dragging a slider creates no new objects.
    private final Vector3f position = new Vector3f();
    private final Vector3f direction = new Vector3f();
    private final ColorRGBA color = new ColorRGBA();

    public Lights(AssetManager assetManager, Node scene, ViewPort viewPort, Vector3f subject) {
        this.assetManager = assetManager;
        this.scene = scene;
        this.viewPort = viewPort;
        this.subject = subject.clone();
    }

    /**
     * Puts a new light in the studio, aimed at the subject.
     * Angle is in degrees around the subject (0 = beside the camera, negative = camera-left),
     * height and distance are in metres.
     */
    public StudioLight add(Equipment equipment, float angle, float height, float distance,
                           float stops, boolean castsShadows) {
        Light engineLight = createEngineLight(equipment);
        scene.addLight(engineLight);

        AbstractShadowRenderer shadows = castsShadows ? createShadows(equipment, engineLight) : null;
        if (shadows != null) {
            viewPort.addProcessor(shadows);
        }

        StudioLight light = new StudioLight(equipment, stops, DAYLIGHT_KELVIN, engineLight, shadows);
        lights.add(light);
        setPlacement(light, angle, height, distance);
        applyColor(light);
        return light;
    }

    /** Takes one light out of the studio, together with its shadows. */
    public void remove(StudioLight light) {
        scene.removeLight(light.engineLight);
        if (light.shadows != null) {
            viewPort.removeProcessor(light.shadows);
        }
        lights.remove(light);
    }

    /** Removes every light, for example before applying a preset. */
    public void clear() {
        // Copy first, because remove() changes the list we would be looping over.
        for (StudioLight light : new ArrayList<>(lights)) {
            remove(light);
        }
    }

    /** The lights currently in the studio, in the order they were added. */
    public List<StudioLight> getAll() {
        return Collections.unmodifiableList(lights);
    }

    /** Sets power in stops: +1 is twice as bright, -1 half as bright. */
    public void setPower(StudioLight light, float stops) {
        light.setStops(stops);
        applyColor(light);
    }

    /** Sets colour temperature in Kelvin: about 3200 K is tungsten, 5500 K daylight. */
    public void setKelvin(StudioLight light, float kelvin) {
        light.setKelvin(kelvin);
        applyColor(light);
    }

    /** Places the light around the subject and re-aims it, like moving a light stand. */
    public void setPlacement(StudioLight light, float angle, float height, float distance) {
        light.setPlacement(
                wrapAngle(angle),
                FastMath.clamp(height, MIN_HEIGHT, MAX_HEIGHT),
                FastMath.clamp(distance, MIN_DISTANCE, MAX_DISTANCE));
        applyPosition(light);
    }

    /** Nudges the light from where it is now; used by the keyboard. */
    public void nudge(StudioLight light, float deltaAngle, float deltaHeight, float deltaDistance) {
        setPlacement(light,
                light.getAngle() + deltaAngle,
                light.getHeight() + deltaHeight,
                light.getDistance() + deltaDistance);
    }

    /**
     * Classic three-point lighting: a key light to one side, a weaker fill on the other side
     * to soften the key's shadows, and a rim light behind to separate the subject from the background.
     */
    public void applyThreePoint() {
        clear();
        add(Equipment.SOFTBOX, -45f, 3f, 3.5f, 0f, true);
        // Two stops under the key, and no shadows of its own, so it only lifts the dark side.
        add(Equipment.SOFTBOX, 50f, 1.6f, 3.5f, -2f, false);
        add(Equipment.SPOTLIGHT, 150f, 3f, 3.5f, -0.5f, false);
    }

    // Keeps the angle between -180 and 180 so the slider and the light agree after a full turn.
    private static float wrapAngle(float angle) {
        float wrapped = angle % 360f;
        if (wrapped > 180f) {
            wrapped -= 360f;
        } else if (wrapped < -180f) {
            wrapped += 360f;
        }
        return wrapped;
    }

    private Light createEngineLight(Equipment equipment) {
        if (equipment == Equipment.SUN) {
            return new DirectionalLight();
        }
        SpotLight spot = new SpotLight();
        spot.setSpotRange(30f);
        if (equipment == Equipment.SOFTBOX) {
            // The engine has no area lights, so a softbox is a wide spotlight with a long soft edge.
            spot.setSpotInnerAngle(25f * FastMath.DEG_TO_RAD);
            spot.setSpotOuterAngle(60f * FastMath.DEG_TO_RAD);
        } else {
            spot.setSpotInnerAngle(12f * FastMath.DEG_TO_RAD);
            spot.setSpotOuterAngle(16f * FastMath.DEG_TO_RAD);
        }
        return spot;
    }

    private AbstractShadowRenderer createShadows(Equipment equipment, Light engineLight) {
        if (equipment == Equipment.SUN) {
            DirectionalLightShadowRenderer sunShadows =
                    new DirectionalLightShadowRenderer(assetManager, SHADOW_MAP_SIZE, SUN_SHADOW_SPLITS);
            sunShadows.setLight((DirectionalLight) engineLight);
            return sunShadows;
        }
        SpotLightShadowRenderer spotShadows = new SpotLightShadowRenderer(assetManager, SHADOW_MAP_SIZE);
        spotShadows.setLight((SpotLight) engineLight);
        // A softbox should give soft-edged shadows; a spotlight keeps the default crisp edge.
        if (equipment == Equipment.SOFTBOX) {
            spotShadows.setEdgeFilteringMode(EdgeFilteringMode.PCFPOISSON);
        }
        return spotShadows;
    }

    private void applyPosition(StudioLight light) {
        // Angle and distance describe a circle on the floor around the subject; the camera looks
        // along -Z, so angle 0 (sin 0, cos 1) is on the camera's side and negative angles are on its left.
        float radians = light.getAngle() * FastMath.DEG_TO_RAD;
        position.set(
                subject.x + FastMath.sin(radians) * light.getDistance(),
                light.getHeight(),
                subject.z + FastMath.cos(radians) * light.getDistance());
        // Direction = from the light towards the subject, length 1.
        subject.subtract(position, direction).normalizeLocal();

        if (light.engineLight instanceof SpotLight spot) {
            spot.setPosition(position);
            spot.setDirection(direction);
        } else if (light.engineLight instanceof DirectionalLight sun) {
            // The sun has no position; only the angle its rays arrive at matters.
            sun.setDirection(direction);
        }
    }

    private void applyColor(StudioLight light) {
        float brightness = light.getEquipment().getBaseIntensity() * PhotoUnits.stopsToMultiplier(light.getStops());
        PhotoUnits.kelvinToColor(light.getKelvin(), color).multLocal(brightness);
        // Keep alpha at 1; only the colour channels carry the brightness.
        color.a = 1f;
        light.engineLight.setColor(color);
    }
}
