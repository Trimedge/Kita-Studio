package com.kitastudio.ui;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.kitastudio.lights.Equipment;
import com.kitastudio.lights.ReflectorSurface;
import java.util.List;
import org.junit.jupiter.api.Test;

class PlanDrawingTest {

    private static final float WIDTH = 480f;
    private static final float HEIGHT = 380f;

    private static PlanDrawing.LightMark light(String name, float x, float z) {
        return new PlanDrawing.LightMark(name, Equipment.SOFTBOX, x, z, 0f, 2f, (float) Math.hypot(x, z), 0f,
                5500f, 1f, ReflectorSurface.WHITE, false);
    }

    private static PlanDrawing.CameraMark cameraAt(float z) {
        return new PlanDrawing.CameraMark(0f, z, 1.6f, 0f, -1f, 40f, 50f, "f/8", "Free");
    }

    private static PlanDrawing.Plan plan(List<PlanDrawing.LightMark> lights, List<PlanDrawing.PropMark> props,
                                         float cameraZ) {
        return new PlanDrawing.Plan(0f, 0f, lights, props, cameraAt(cameraZ));
    }

    @Test
    void fitsEveryLightInsideThePlan() {
        PlanDrawing.Plan plan = plan(List.of(light("Key", -6f, 2f), light("Rim", 4f, -7f), light("Fill", 1f, 1f)),
                List.of(), 3f);
        PlanDrawing.View view = PlanDrawing.fit(plan, 0, 0, WIDTH, HEIGHT);
        for (PlanDrawing.LightMark mark : plan.lights()) {
            assertTrue(view.contains(view.toX(mark.x()), view.toY(mark.z())), mark.name() + " is off the plan");
        }
    }

    @Test
    void aFarCameraDoesNotShrinkTheLights() {
        List<PlanDrawing.LightMark> lights = List.of(light("Key", -2f, 2f));
        PlanDrawing.View near = PlanDrawing.fit(plan(lights, List.of(), 1f), 0, 0, WIDTH, HEIGHT);
        PlanDrawing.View far = PlanDrawing.fit(plan(lights, List.of(), 30f), 0, 0, WIDTH, HEIGHT);
        assertEquals(near.pixelsPerMetre(), far.pixelsPerMetre(), 1e-4f);
    }

    @Test
    void pointerPositionsTurnBackIntoTheSameMetres() {
        PlanDrawing.View view = PlanDrawing.fit(plan(List.of(light("Key", -2f, 2f)), List.of(), 9f), 10, 20,
                WIDTH, HEIGHT);
        // Towards the starting camera (+z) is down the picture, camera-left (-x) is left.
        assertTrue(view.toY(1f) > view.toY(0f));
        assertTrue(view.toX(-1f) < view.toX(0f));
        assertEquals(-1.25f, view.toMetresX(view.toX(-1.25f)), 1e-4f);
        assertEquals(2.5f, view.toMetresZ(view.toY(2.5f)), 1e-4f);
    }

    @Test
    void picksTheLightUnderThePointer() {
        PlanDrawing.Plan plan = plan(List.of(light("Key", -2f, 2f), light("Fill", 2f, 2f)), List.of(), 9f);
        PlanDrawing.View view = PlanDrawing.fit(plan, 0, 0, WIDTH, HEIGHT);
        assertEquals(1, PlanDrawing.lightAt(plan, view, view.toX(2f) + 3f, view.toY(2f) - 3f));
        assertEquals(-1, PlanDrawing.lightAt(plan, view, view.toX(0f), view.toY(2f)));
    }

    @Test
    void findsATurnedObjectByItsFootprint() {
        // 2 m wide and 0.4 m deep, turned a quarter: the engine turns anticlockwise from above, so its width runs
        // front to back.
        PlanDrawing.PropMark bench = new PlanDrawing.PropMark("Bench", 0f, 0f, 90f, 2f, 0.4f, 2f, false);
        PlanDrawing.Plan plan = plan(List.of(), List.of(bench), 9f);
        PlanDrawing.View view = PlanDrawing.fit(plan, 0, 0, WIDTH, HEIGHT);
        assertEquals(0, PlanDrawing.propAt(plan, view, view.toX(0f), view.toY(0.8f)));
        assertEquals(-1, PlanDrawing.propAt(plan, view, view.toX(0.8f), view.toY(0f)));
    }
}
