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
import com.jme3.renderer.queue.RenderQueue.Bucket;
import com.jme3.scene.Node;
import com.jme3.scene.Spatial;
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
    private static final float REACH = 30f;
    // A 1 m white reflector 1.5 m from the subject bounces about 2 stops under its light, a classic fill ratio.
    private static final float BOUNCE_GAIN = 4f;
    private static final float REFLECTOR_INNER_ANGLE = 20f;
    private static final float REFLECTOR_OUTER_ANGLE = 55f;
    // Any distance works: only the sun's direction matters.
    private static final float SUN_FLARE_DISTANCE = 10f;

    private final AssetManager assetManager;
    private final Node scene;
    private final ShadowHost shadowHost;
    private final Vector3f subject;
    private final List<StudioLight> lights = new ArrayList<>();
    // One read-only view, so code checking the lights every frame makes no new objects.
    private final List<StudioLight> readOnly = Collections.unmodifiableList(lights);
    // One node so all markers can be hidden for exports.
    private final Node markers = new Node("Light markers");
    private boolean markersVisible = true;
    private final CollisionResults hits = new CollisionResults();
    private float pickDistance;

    // AGENTS.md rule 5.
    private int shadowMapSize = 2048;
    private boolean smoothShadowEdges = true;
    private boolean shadowsOn = true;

    // Reused so holding a key or dragging a slider creates no new objects.
    private final Vector3f position = new Vector3f();
    private final Vector3f direction = new Vector3f();
    private final ColorRGBA color = new ColorRGBA();
    private final Vector3f toSubject = new Vector3f();
    private final Vector3f toLight = new Vector3f();
    private final Vector3f aim = new Vector3f();
    private final ColorRGBA bounce = new ColorRGBA();
    private final ColorRGBA tint = new ColorRGBA();
    private final Ray flareRay = new Ray();
    private final Vector3f toFlare = new Vector3f();
    private float sourceDistance;

    public Lights(AssetManager assetManager, Node scene, ShadowHost shadowHost, Vector3f subject) {
        this.assetManager = assetManager;
        this.scene = scene;
        this.shadowHost = shadowHost;
        this.subject = subject.clone();
        scene.attachChild(markers);
    }

    /** Angle in degrees (0 beside the camera, negative camera-left), metres otherwise. */
    public StudioLight add(Equipment equipment, float angle, float height, float distance,
                           float stops, boolean castsShadows) {
        Light engineLight = createEngineLight(equipment);
        scene.addLight(engineLight);

        // A reflector's bounce is soft fill; leaving out its shadow also keeps it cheap.
        boolean shadows = castsShadows && !equipment.isReflector();
        StudioLight light = new StudioLight(equipment, nextName(equipment), shadows, stops, DAYLIGHT_KELVIN,
                engineLight);
        lights.add(light);
        light.marker = LightMarker.create(assetManager, equipment);
        markers.attachChild(light.marker);
        attachShadow(light);
        setPlacement(light, angle, height, distance);
        applySize(light);
        applyColor(light);
        updateBounces();
        return light;
    }

    public void remove(StudioLight light) {
        scene.removeLight(light.engineLight);
        detachShadow(light);
        lights.remove(light);
        light.marker.removeFromParent();
        updateBounces();
    }

    public void clear() {
        for (StudioLight light : new ArrayList<>(lights)) {
            remove(light);
        }
    }

    public List<StudioLight> getAll() {
        return readOnly;
    }

    /** The point every light faces. */
    public Vector3f getSubject(Vector3f store) {
        return store.set(subject);
    }

    public List<LightSettings> captureAll() {
        List<LightSettings> all = new ArrayList<>(lights.size());
        for (StudioLight light : lights) {
            all.add(new LightSettings(light.getEquipment(), light.castsShadows(), light.getAngle(),
                    light.getHeight(), light.getDistance(), light.getStops(), light.getKelvin(),
                    light.getSize(), light.getSurface(), light.isLocked()));
        }
        return List.copyOf(all);
    }

    /** Equipment and shadows stay as they are: both are fixed when a light is made. */
    public void setAll(StudioLight light, LightSettings settings) {
        setPlacement(light, settings.angle(), settings.height(), settings.distance());
        setPower(light, settings.stops());
        setKelvin(light, settings.kelvin());
        setSize(light, settings.size());
        setSurface(light, settings.surface());
        setLocked(light, settings.locked());
    }

    public StudioLight add(LightSettings settings) {
        StudioLight light = add(settings.equipment(), settings.angle(), settings.height(), settings.distance(),
                settings.stops(), settings.castsShadows());
        setAll(light, settings);
        return light;
    }

    /** Names are made again ("Softbox 1"…), as when a scene is opened. */
    public void replaceAll(List<LightSettings> settings) {
        clear();
        for (LightSettings each : settings) {
            add(each);
        }
    }

    public void move(StudioLight light, int steps) {
        int from = lights.indexOf(light);
        int to = Math.max(0, Math.min(lights.size() - 1, from + steps));
        if (from >= 0 && to != from) {
            lights.remove(from);
            lights.add(to, light);
        }
    }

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

    /** +1 stop is twice as bright. */
    public void setPower(StudioLight light, float stops) {
        light.setStops(stops);
        applyColor(light);
        updateBounces();
    }

    public void setKelvin(StudioLight light, float kelvin) {
        light.setKelvin(kelvin);
        applyColor(light);
        updateBounces();
    }

    public void setSurface(StudioLight light, ReflectorSurface surface) {
        if (!light.getEquipment().isReflector()) {
            return;
        }
        light.setSurface(surface);
        applyColor(light);
        updateBounces();
    }

    /** Metres for softbox/reflector, beam degrees for a spotlight; ignored for bulbs and the sun. */
    public void setSize(StudioLight light, float size) {
        Equipment equipment = light.getEquipment();
        if (!equipment.hasSize()) {
            return;
        }
        light.setSize(FastMath.clamp(size, equipment.getMinSize(), equipment.getMaxSize()));
        applySize(light);
        updateBounces();
    }

    public void setPlacement(StudioLight light, float angle, float height, float distance) {
        light.setPlacement(
                wrapAngle(angle),
                FastMath.clamp(height, MIN_HEIGHT, MAX_HEIGHT),
                FastMath.clamp(distance, MIN_DISTANCE, MAX_DISTANCE));
        applyPosition(light);
        updateBounces();
    }

    public Vector3f positionOf(StudioLight light, Vector3f store) {
        return store.set(light.marker.getLocalTranslation());
    }

    /** Converted to angle, height and distance so the limits apply. */
    public void placeAt(StudioLight light, Vector3f point) {
        float dx = point.x - subject.x;
        float dz = point.z - subject.z;
        float distance = FastMath.sqrt(dx * dx + dz * dz);
        // Straight above the subject there is no angle to read; keep the old one.
        float angle = distance < 1e-4f ? light.getAngle() : FastMath.atan2(dx, dz) * FastMath.RAD_TO_DEG;
        setPlacement(light, angle, point.y, distance);
    }

    /** Hidden markers cannot be clicked, so an unseen light is never grabbed by accident. */
    public StudioLight pick(Ray ray) {
        StudioLight nearest = null;
        pickDistance = Float.MAX_VALUE;
        if (markers.getParent() == null) {
            return null;
        }
        for (StudioLight light : lights) {
            if (light.isLocked()) {
                continue;
            }
            hits.clear();
            light.marker.collideWith(ray, hits);
            if (hits.size() > 0 && hits.getClosestCollision().getDistance() < pickDistance) {
                pickDistance = hits.getClosestCollision().getDistance();
                nearest = light;
            }
        }
        return nearest;
    }

    public void setLocked(StudioLight light, boolean locked) {
        light.setLocked(locked);
    }

    public float getPickDistance() {
        return pickDistance;
    }

    public boolean areMarkersVisible() {
        return markersVisible;
    }

    public void setMarkersVisible(boolean visible) {
        markersVisible = visible;
        setMarkersShown(visible);
    }

    /** For export frames; showing again only restores markers the user has not hidden. */
    public void setMarkersShown(boolean shown) {
        if (shown && markersVisible && markers.getParent() == null) {
            scene.attachChild(markers);
        } else if (!shown) {
            markers.removeFromParent();
        }
    }

    public void nudge(StudioLight light, float deltaAngle, float deltaHeight, float deltaDistance) {
        setPlacement(light,
                light.getAngle() + deltaAngle,
                light.getHeight() + deltaHeight,
                light.getDistance() + deltaDistance);
    }

    public void apply(LightingSetup setup) {
        clear();
        for (LightingSetup.Placement place : setup.getPlacements()) {
            add(place.equipment(), place.angle(), place.height(), place.distance(),
                    place.stops(), place.castsShadows());
        }
    }

    /** Rebuilds every shadow: a shadow map's size is fixed when it is made. */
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

    /** Off drops every shadow and its shadow maps, the biggest saving on weak graphics. */
    public void setShadowsOn(boolean on) {
        if (on == shadowsOn) {
            return;
        }
        shadowsOn = on;
        for (StudioLight light : lights) {
            detachShadow(light);
            attachShadow(light);
        }
    }

    // So the slider and the light agree after a full turn.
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
                SpotLight spot = new SpotLight();
                spot.setSpotRange(REACH);
                return spot;
        }
    }

    // No area lights in the engine: a softbox is a spotlight whose cone and soft edge grow with size (1 m = 60 degrees).
    private void applySize(StudioLight light) {
        if (!(light.engineLight instanceof SpotLight spot)) {
            return;
        }
        Equipment equipment = light.getEquipment();
        float outer;
        float inner;
        if (equipment == Equipment.SOFTBOX) {
            outer = 30f + light.getSize() * 30f;
            inner = outer * 0.42f;
        } else if (equipment == Equipment.REFLECTOR) {
            outer = REFLECTOR_OUTER_ANGLE;
            inner = REFLECTOR_INNER_ANGLE;
        } else {
            outer = light.getSize();
            inner = outer * 0.75f;
        }
        spot.setSpotInnerAngle(inner * FastMath.DEG_TO_RAD);
        spot.setSpotOuterAngle(outer * FastMath.DEG_TO_RAD);
        if (equipment == Equipment.SOFTBOX || equipment == Equipment.REFLECTOR) {
            light.marker.setLocalScale(light.getSize(), light.getSize(), 1f);
        }
    }

    private void attachShadow(StudioLight light) {
        if (!light.castsShadows() || !shadowsOn) {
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
            // Six shadow maps (one per cube face): the costliest.
            PointLightShadowFilter bulbShadow = new PointLightShadowFilter(assetManager, shadowMapSize);
            bulbShadow.setLight(bulb);
            shadow = bulbShadow;
        } else {
            SpotLightShadowFilter spotShadow = new SpotLightShadowFilter(assetManager, shadowMapSize);
            spotShadow.setLight((SpotLight) engineLight);
            shadow = spotShadow;
        }
        boolean soft = equipment == Equipment.SOFTBOX;
        if (smoothShadowEdges) {
            shadow.setEdgeFilteringMode(soft ? EdgeFilteringMode.PCFPOISSON : EdgeFilteringMode.PCF4);
        } else {
            shadow.setEdgeFilteringMode(soft ? EdgeFilteringMode.PCF4 : EdgeFilteringMode.Bilinear);
        }
        return shadow;
    }

    private void applyPosition(StudioLight light) {
        // The camera looks along -Z, so angle 0 is on the camera's side and negative angles on its left.
        float radians = light.getAngle() * FastMath.DEG_TO_RAD;
        position.set(
                subject.x + FastMath.sin(radians) * light.getDistance(),
                light.getHeight(),
                subject.z + FastMath.cos(radians) * light.getDistance());
        subject.subtract(position, direction).normalizeLocal();

        if (light.engineLight instanceof SpotLight spot) {
            spot.setPosition(position);
            spot.setDirection(direction);
        } else if (light.engineLight instanceof PointLight bulb) {
            bulb.setPosition(position);
        } else if (light.engineLight instanceof DirectionalLight sun) {
            sun.setDirection(direction);
        }
        light.marker.setLocalTranslation(position);
        light.marker.lookAt(subject, Vector3f.UNIT_Y);
    }

    private void applyColor(StudioLight light) {
        if (light.getEquipment().isReflector()) {
            // Engine light colour comes from updateBounces; the disc shows the surface.
            light.getSurface().markerColour(light.markerColour);
            light.marker.getMaterial().setColor("Color", light.markerColour);
            return;
        }
        float brightness = light.getEquipment().getBaseIntensity() * PhotoUnits.stopsToMultiplier(light.getStops());
        PhotoUnits.kelvinToColor(light.getKelvin(), color).multLocal(brightness);
        color.a = 1f;
        light.engineLight.setColor(color);
        PhotoUnits.kelvinToColor(light.getKelvin(), light.markerColour);
        light.markerColour.a = 1f;
        light.marker.getMaterial().setColor("Color", light.markerColour);
    }

    private void updateBounces() {
        for (StudioLight light : lights) {
            if (light.getEquipment().isReflector()) {
                applyBounce(light);
            }
        }
    }

    private void applyBounce(StudioLight reflector) {
        SpotLight out = (SpotLight) reflector.engineLight;
        Vector3f at = out.getPosition();
        subject.subtract(at, toSubject);
        float subjectDistance = toSubject.length();
        toSubject.divideLocal(subjectDistance);
        bounce.set(0f, 0f, 0f, 1f);
        aim.set(toSubject);
        float strongest = 0f;
        for (StudioLight source : lights) {
            // One bounce only: reflectors do not feed each other.
            if (source.getEquipment().isReflector()) {
                continue;
            }
            float share = incoming(source, at);
            if (share <= 0f) {
                continue;
            }
            ColorRGBA c = source.engineLight.getColor();
            bounce.r += c.r * share;
            bounce.g += c.g * share;
            bounce.b += c.b * share;
            float brightness = share * (c.r + c.g + c.b);
            if (brightness > strongest) {
                strongest = brightness;
                aim.set(toSubject).addLocal(toLight);
            }
        }
        // Share reaching the subject: the solid angle the disc fills as seen from it.
        float r = reflector.getSize() / 2f;
        float scale = BOUNCE_GAIN * reflector.getSurface().getStrength() * r * r
                / (subjectDistance * subjectDistance + r * r);
        PhotoUnits.kelvinToColor(reflector.getSurface().getKelvin(), tint);
        bounce.set(bounce.r * scale * tint.r, bounce.g * scale * tint.g, bounce.b * scale * tint.b, 1f);
        out.setColor(bounce);
        if (aim.x * aim.x + aim.z * aim.z < 1e-6f) {
            // Straight up or down would break lookAt.
            aim.set(toSubject);
        }
        position.set(at).addLocal(aim);
        reflector.marker.lookAt(position, Vector3f.UNIT_Y);
    }

    // Leaves the direction from the reflector to the source in toLight.
    private float incoming(StudioLight source, Vector3f at) {
        float share = reaching(source, at, toLight);
        // Tilted to halve the angle, the two cosines multiply to (1 + cos) / 2.
        return (1f + toSubject.dot(toLight)) / 2f * share;
    }

    // 0-1: engine fall-off over REACH and spotlight cone. Sets {@code toward} and sourceDistance (endless for the sun).
    private float reaching(StudioLight source, Vector3f at, Vector3f toward) {
        if (source.engineLight instanceof DirectionalLight sun) {
            toward.set(sun.getDirection()).negateLocal();
            sourceDistance = Float.POSITIVE_INFINITY;
            return 1f;
        }
        Vector3f from = source.engineLight instanceof SpotLight spot
                ? spot.getPosition()
                : ((PointLight) source.engineLight).getPosition();
        from.subtract(at, toward);
        float d = toward.length();
        if (d < 1e-4f) {
            return 0f;
        }
        toward.divideLocal(d);
        sourceDistance = d;
        float reach = Math.max(0f, 1f - d / REACH);
        if (source.engineLight instanceof SpotLight spot) {
            float cos = -toward.dot(spot.getDirection());
            float cosOuter = FastMath.cos(spot.getSpotOuterAngle());
            float cosInner = FastMath.cos(spot.getSpotInnerAngle());
            return reach * FastMath.clamp((cos - cosOuter) / (cosInner - cosOuter), 0f, 1f);
        }
        return reach;
    }

    /** Lens flare sources; writes positions and colours, returns the count. Runs every frame, so no allocation. */
    public int flareSources(Vector3f eye, Vector3f[] positions, ColorRGBA[] colours) {
        int count = 0;
        for (StudioLight light : lights) {
            if (count == positions.length) {
                break;
            }
            if (light.getEquipment().isReflector()) {
                continue;
            }
            float shine = reaching(light, eye, toFlare);
            if (shine <= 0f || blocked(eye, toFlare, sourceDistance)) {
                continue;
            }
            positions[count].set(toFlare).multLocal(Math.min(sourceDistance, SUN_FLARE_DISTANCE)).addLocal(eye);
            ColorRGBA c = light.engineLight.getColor();
            colours[count].set(c.r * shine, c.g * shine, c.b * shine, 1f);
            count++;
        }
        return count;
    }

    // Light markers and the backdrop picture do not count.
    private boolean blocked(Vector3f eye, Vector3f toward, float distance) {
        flareRay.setOrigin(eye);
        flareRay.setDirection(toward);
        for (Spatial child : scene.getChildren()) {
            if (child == markers || child.getQueueBucket() == Bucket.Sky) {
                continue;
            }
            hits.clear();
            child.collideWith(flareRay, hits);
            if (hits.size() > 0 && hits.getClosestCollision().getDistance() < distance) {
                return true;
            }
        }
        return false;
    }
}
