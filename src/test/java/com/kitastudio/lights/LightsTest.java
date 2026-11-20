package com.kitastudio.lights;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.jme3.asset.DesktopAssetManager;
import com.jme3.math.ColorRGBA;
import com.jme3.math.Vector3f;
import com.jme3.scene.Node;
import com.jme3.shadow.AbstractShadowFilter;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class LightsTest {

    private Lights lights;
    private final List<AbstractShadowFilter<?>> shown = new ArrayList<>();

    @BeforeEach
    void setUp() {
        ShadowHost host = new ShadowHost() {
            @Override
            public void addShadow(AbstractShadowFilter<?> shadow) {
                shown.add(shadow);
            }

            @Override
            public void removeShadow(AbstractShadowFilter<?> shadow) {
                shown.remove(shadow);
            }
        };
        lights = new Lights(new DesktopAssetManager(true), new Node("scene"), host, new Vector3f(0, 1, 0));
    }

    private static ColorRGBA bounce(StudioLight reflector) {
        return reflector.engineLight.getColor();
    }

    @Test
    void bounceFollowsTheKeyLight() {
        StudioLight key = lights.add(Equipment.SOFTBOX, -45, 3.5f, 4, 0, false);
        StudioLight reflector = lights.add(Equipment.REFLECTOR, 50, 1, 1.5f, 0, false);
        float r0 = bounce(reflector).r;
        assertTrue(r0 > 0f);

        lights.setPower(key, 1);
        assertEquals(2 * r0, bounce(reflector).r, r0 * 1e-4f);

        lights.remove(key);
        assertEquals(0f, bounce(reflector).r);
    }

    @Test
    void replacingLightsBuildsTheSameLightsAndShadows() {
        StudioLight key = lights.add(Equipment.SOFTBOX, -45, 3.5f, 4, 1, true);
        lights.setKelvin(key, 3200);
        StudioLight reflector = lights.add(Equipment.REFLECTOR, 50, 1, 1.5f, 0, false);
        lights.setSurface(reflector, ReflectorSurface.GOLD);
        lights.setLocked(reflector, true);
        List<LightSettings> before = lights.captureAll();

        lights.replaceAll(List.of());
        lights.replaceAll(before);

        assertEquals(before, lights.captureAll());
        assertEquals(1, shown.size());
    }

    @Test
    void closerAndBiggerReflectorsBounceMore() {
        lights.add(Equipment.SOFTBOX, -45, 3.5f, 4, 0, false);
        StudioLight reflector = lights.add(Equipment.REFLECTOR, 50, 1, 1.0f, 0, false);
        float near = bounce(reflector).r;
        lights.setPlacement(reflector, 50, 1, 3.0f);
        assertTrue(near > bounce(reflector).r);

        lights.setSize(reflector, 1.5f);
        float big = bounce(reflector).r;
        lights.setSize(reflector, 0.5f);
        assertTrue(big > bounce(reflector).r);
    }

    @Test
    void goldWarmsTheBounce() {
        lights.add(Equipment.SOFTBOX, -45, 3.5f, 4, 0, false);
        StudioLight reflector = lights.add(Equipment.REFLECTOR, 50, 1, 1.5f, 0, false);
        float white = bounce(reflector).b / bounce(reflector).r;
        lights.setSurface(reflector, ReflectorSurface.GOLD);
        float gold = bounce(reflector).b / bounce(reflector).r;
        assertTrue(gold < 0.8f * white);
    }

    @Test
    void lightBehindTheReflectorBouncesNothing() {
        lights.add(Equipment.SOFTBOX, 50, 1, 8, 0, false);
        StudioLight reflector = lights.add(Equipment.REFLECTOR, 50, 1, 1.5f, 0, false);
        assertEquals(0f, bounce(reflector).r, 1e-6f);
    }

    @Test
    void placingAtAPointGivesTheSamePlacementBack() {
        StudioLight light = lights.add(Equipment.SPOTLIGHT, -60, 2.5f, 3, 0, false);
        Vector3f at = lights.positionOf(light, new Vector3f());
        // Moved 1 m to the right along X, as a gizmo arrow does, then back.
        lights.placeAt(light, at.add(1, 0, 0));
        assertEquals(at.x + 1, lights.positionOf(light, new Vector3f()).x, 1e-4f);
        lights.placeAt(light, at);
        assertEquals(-60f, light.getAngle(), 1e-3f);
        assertEquals(2.5f, light.getHeight(), 1e-4f);
        assertEquals(3f, light.getDistance(), 1e-4f);
    }

    @Test
    void lightsAddedWithShadowsOffGetTheirShadowBack() {
        lights.add(Equipment.SPOTLIGHT, -60, 2.5f, 3, 0, true);
        lights.setShadowsOn(false);
        lights.add(Equipment.SUN, 30, 5, 6, 0, true);
        lights.setShadowDetail(1024, false);
        assertTrue(shown.isEmpty());

        lights.setShadowsOn(true);
        assertEquals(2, shown.size());
    }
}
