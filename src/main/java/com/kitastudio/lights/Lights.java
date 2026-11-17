package com.kitastudio.lights;

import com.jme3.asset.AssetManager;
import com.jme3.light.DirectionalLight;
import com.jme3.light.Light;
import com.jme3.light.PointLight;
import com.jme3.light.SpotLight;
import com.jme3.math.ColorRGBA;
import com.jme3.math.FastMath;
import com.jme3.collision.CollisionResults;
import com.jme3.math.Ray;
import com.jme3.math.Vector3f;
import com.jme3.scene.Node;
import com.jme3.shadow.AbstractShadowFilter;
import com.jme3.shadow.DirectionalLightShadowFilter;
import com.jme3.shadow.EdgeFilteringMode;
import com.jme3.shadow.PointLightShadowFilter;
import com.jme3.shadow.SpotLightShadowFilter;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** All studio lights: takes photography terms and turns them into engine lights and shadows. */
public class Lights {

    public static final float DAYLIGHT_KELVIN = 5500f;
    public static final float MIN_HEIGHT = 0.2f;
    public static final float MAX_HEIGHT = 6f;
    public static final float MIN_DISTANCE = 0.5f;
    public static final float MAX_DISTANCE = 10f;

    private static final int SUN_SHADOW_SPLITS = 3;
    // How far a bulb or spotlight reaches, in metres.
    private static final float REACH = 30f;

    private final AssetManager assetManager;
    private final Node scene;
    private final ShadowHost shadowHost;
    private final Vector3f subject;
    private final List<StudioLight> lights = new ArrayList<>();
    // The light markers live under one node, so they can all be hidden at once for exported pictures.
    private final Node markers = new Node("Light markers");
    // The user's choice from the studio's "Lights" toggle; exports hide the markers for a frame on top of it.
    private boolean markersVisible = true;
    // Reused by pick(), which runs on every click in the 3D view.
    private final CollisionResults hits = new CollisionResults();
    private float pickDistance;

    // Shadow detail, set from the quality setting (AGENTS.md rule 5).
    private int shadowMapSize = 2048;
    private boolean smoothShadowEdges = true;

    // Reused whenever a light moves or changes, so holding a key or dragging a slider creates no new objects.
    private final Vector3f position = new Vector3f();
    private final Vector3f direction = new Vector3f();
    private final ColorRGBA color = new ColorRGBA();

    public Lights(AssetManager assetManager, Node scene, ShadowHost shadowHost, Vector3f subject) {
        this.assetManager = assetManager;
        this.scene = scene;
        this.shadowHost = shadowHost;
        this.subject = subject.clone();
        scene.attachChild(markers);
    }

    /** Adds a light aimed at the subject; angle in degrees (0 beside the camera, negative camera-left), metres otherwise. */
    public StudioLight add(Equipment equipment, float angle, float height, float distance,
                           float stops, boolean castsShadows) {
        Light engineLight = createEngineLight(equipment);
        scene.addLight(engineLight);

        StudioLight light = new StudioLight(equipment, nextName(equipment), castsShadows, stops, DAYLIGHT_KELVIN,
                engineLight);
        lights.add(light);
        light.marker = LightMarker.create(assetManager, equipment);
        markers.attachChild(light.marker);
        attachShadow(light);
        setPlacement(light, angle, height, distance);
        applySize(light);
        applyColor(light);
        return light;
    }

    /** Takes one light out of the studio, together with its shadows. */
    public void remove(StudioLight light) {
        scene.removeLight(light.engineLight);
        detachShadow(light);
        lights.remove(light);
        light.marker.removeFromParent();
    }

    /** Removes every light, for example before applying a setup. */
    public void clear() {
        // Copy first, because remove() changes the list we would be looping over.
        for (StudioLight light : new ArrayList<>(lights)) {
            remove(light);
        }
    }

    /** The lights currently in the studio, in list order: the order they were added, unless rearranged. */
    public List<StudioLight> getAll() {
        return Collections.unmodifiableList(lights);
    }

    /** Moves a light up (negative {@code steps}) or down the list, stopping at either end. */
    public void move(StudioLight light, int steps) {
        int from = lights.indexOf(light);
        int to = Math.max(0, Math.min(lights.size() - 1, from + steps));
        if (from >= 0 && to != from) {
            lights.remove(from);
            lights.add(to, light);
        }
    }

    // "Softbox 1", "Softbox 2"...: the lowest number no light of this kind is using.
    private String nextName(Equipment equipment) {
        int number = 1;
        while (nameTaken(equipment.getDisplayName() + " " + number)) {
            number++;
        }
        return equipment.getDisplayName() + " " + number;
    }

    private boolean nameTaken(String name) {
        for (StudioLight light : lights) {
            if (light.getName().equals(name)) {
                return true;
            }
        }
        return false;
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

    /**
     * Sets the light's size: a softbox's size in metres (bigger spreads wider and softer),
     * or a spotlight's beam angle in degrees. Does nothing for bulbs and the sun.
     */
    public void setSize(StudioLight light, float size) {
        Equipment equipment = light.getEquipment();
        if (!equipment.hasSize()) {
            return;
        }
        light.setSize(FastMath.clamp(size, equipment.getMinSize(), equipment.getMaxSize()));
        applySize(light);
    }

    /** Places the light around the subject and re-aims it, like moving a light stand. */
    public void setPlacement(StudioLight light, float angle, float height, float distance) {
        light.setPlacement(
                wrapAngle(angle),
                FastMath.clamp(height, MIN_HEIGHT, MAX_HEIGHT),
                FastMath.clamp(distance, MIN_DISTANCE, MAX_DISTANCE));
        applyPosition(light);
    }

    /**
     * The light whose marker {@code ray} (a line from the camera through the mouse) hits first, or null.
     * Hidden markers cannot be clicked, so an unseen light is never grabbed by accident.
     */
    public StudioLight pick(Ray ray) {
        StudioLight nearest = null;
        pickDistance = Float.MAX_VALUE;
        if (markers.getParent() == null) {
            return null;
        }
        for (StudioLight light : lights) {
            hits.clear();
            light.marker.collideWith(ray, hits);
            if (hits.size() > 0 && hits.getClosestCollision().getDistance() < pickDistance) {
                pickDistance = hits.getClosestCollision().getDistance();
                nearest = light;
            }
        }
        return nearest;
    }

    /** How far along the ray the last {@link #pick} found its light, so it can be compared with props. */
    public float getPickDistance() {
        return pickDistance;
    }

    public boolean areMarkersVisible() {
        return markersVisible;
    }

    /** Shows or hides the light markers in the view, as the user chose; the lights keep shining either way. */
    public void setMarkersVisible(boolean visible) {
        markersVisible = visible;
        setMarkersShown(visible);
    }

    /**
     * Hides every light marker for the frame an export or preview is taken from. Showing them again
     * only brings them back if the user has not hidden them.
     */
    public void setMarkersShown(boolean shown) {
        if (shown && markersVisible && markers.getParent() == null) {
            scene.attachChild(markers);
        } else if (!shown) {
            markers.removeFromParent();
        }
    }

    /** Nudges the light from where it is now; used by the keyboard. */
    public void nudge(StudioLight light, float deltaAngle, float deltaHeight, float deltaDistance) {
        setPlacement(light,
                light.getAngle() + deltaAngle,
                light.getHeight() + deltaHeight,
                light.getDistance() + deltaDistance);
    }

    /** Replaces every light with a classic setup such as Rembrandt or butterfly lighting. */
    public void apply(LightingSetup setup) {
        clear();
        for (LightingSetup.Placement place : setup.getPlacements()) {
            add(place.equipment(), place.angle(), place.height(), place.distance(),
                    place.stops(), place.castsShadows());
        }
    }

    /** Sets shadow picture size and edge blending; rebuilds every shadow, as the size is fixed when one is made. */
    public void setShadowDetail(int mapSize, boolean smoothEdges) {
        if (mapSize == shadowMapSize && smoothEdges == smoothShadowEdges) {
            return;
        }
        shadowMapSize = mapSize;
        smoothShadowEdges = smoothEdges;
        for (StudioLight light : lights) {
            detachShadow(light);
            attachShadow(light);
        }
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
        switch (equipment) {
            case SUN:
                return new DirectionalLight();
            case BARE_BULB:
                PointLight bulb = new PointLight();
                bulb.setRadius(REACH);
                return bulb;
            default:
                // Its cone angles are set by applySize.
                SpotLight spot = new SpotLight();
                spot.setSpotRange(REACH);
                return spot;
        }
    }

    // The engine has no area lights, so a softbox is a spotlight whose cone and soft edge grow with its
    // size: 1 m gives a 60 degree cone fading over its outer half. A spotlight's beam is its cone angle,
    // with only a short fade at the edge.
    private void applySize(StudioLight light) {
        if (!(light.engineLight instanceof SpotLight spot)) {
            return;
        }
        float outer;
        float inner;
        if (light.getEquipment() == Equipment.SOFTBOX) {
            outer = 30f + light.getSize() * 30f;
            inner = outer * 0.42f;
        } else {
            outer = light.getSize();
            inner = outer * 0.75f;
        }
        spot.setSpotInnerAngle(inner * FastMath.DEG_TO_RAD);
        spot.setSpotOuterAngle(outer * FastMath.DEG_TO_RAD);
        if (light.getEquipment() == Equipment.SOFTBOX) {
            // The marker panel is as wide as the softbox.
            light.marker.setLocalScale(light.getSize(), light.getSize(), 1f);
        }
    }

    private void attachShadow(StudioLight light) {
        if (!light.castsShadows()) {
            return;
        }
        light.shadow = createShadow(light.getEquipment(), light.engineLight);
        shadowHost.addShadow(light.shadow);
    }

    private void detachShadow(StudioLight light) {
        if (light.shadow != null) {
            shadowHost.removeShadow(light.shadow);
            light.shadow = null;
        }
    }

    private AbstractShadowFilter<?> createShadow(Equipment equipment, Light engineLight) {
        AbstractShadowFilter<?> shadow;
        if (engineLight instanceof DirectionalLight sun) {
            DirectionalLightShadowFilter sunShadow =
                    new DirectionalLightShadowFilter(assetManager, shadowMapSize, SUN_SHADOW_SPLITS);
            sunShadow.setLight(sun);
            shadow = sunShadow;
        } else if (engineLight instanceof PointLight bulb) {
            // A bulb shines every way, so its shadow needs six pictures (one per cube face): the costliest.
            PointLightShadowFilter bulbShadow = new PointLightShadowFilter(assetManager, shadowMapSize);
            bulbShadow.setLight(bulb);
            shadow = bulbShadow;
        } else {
            SpotLightShadowFilter spotShadow = new SpotLightShadowFilter(assetManager, shadowMapSize);
            spotShadow.setLight((SpotLight) engineLight);
            shadow = spotShadow;
        }
        // A softbox gives soft-edged shadows; the others keep crisper edges. Low quality uses cheaper blending.
        boolean soft = equipment == Equipment.SOFTBOX;
        if (smoothShadowEdges) {
            shadow.setEdgeFilteringMode(soft ? EdgeFilteringMode.PCFPOISSON : EdgeFilteringMode.PCF4);
        } else {
            shadow.setEdgeFilteringMode(soft ? EdgeFilteringMode.PCF4 : EdgeFilteringMode.Bilinear);
        }
        return shadow;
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
        } else if (light.engineLight instanceof PointLight bulb) {
            // A bulb shines every way, so only its position matters.
            bulb.setPosition(position);
        } else if (light.engineLight instanceof DirectionalLight sun) {
            // The sun has no position; only the angle its rays arrive at matters.
            sun.setDirection(direction);
        }
        // The marker stands where the light is (for the sun: in the direction its light comes from),
        // facing the subject.
        light.marker.setLocalTranslation(position);
        light.marker.lookAt(subject, Vector3f.UNIT_Y);
    }

    private void applyColor(StudioLight light) {
        float brightness = light.getEquipment().getBaseIntensity() * PhotoUnits.stopsToMultiplier(light.getStops());
        PhotoUnits.kelvinToColor(light.getKelvin(), color).multLocal(brightness);
        // Keep alpha at 1; only the colour channels carry the brightness.
        color.a = 1f;
        light.engineLight.setColor(color);
        // The marker shows the light's colour at full brightness, whatever its power.
        PhotoUnits.kelvinToColor(light.getKelvin(), light.markerColour);
        light.markerColour.a = 1f;
        light.marker.getMaterial().setColor("Color", light.markerColour);
    }
}
