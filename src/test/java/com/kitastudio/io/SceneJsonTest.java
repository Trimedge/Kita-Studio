package com.kitastudio.io;

import static java.nio.charset.StandardCharsets.UTF_8;
import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import org.junit.jupiter.api.Test;

class SceneJsonTest {

    private static SceneData read(String json) throws IOException {
        return SceneJson.read(new ByteArrayInputStream(json.getBytes(UTF_8)));
    }

    @Test
    void keepsCustomShapeSides() throws IOException {
        SceneData scene = new SceneData();
        scene.aspect = "CUSTOM";
        scene.aspectWidth = 7f;
        scene.aspectHeight = 5f;

        SceneData back = read(SceneJson.write(scene));

        assertEquals("CUSTOM", back.aspect);
        assertEquals(7f, back.aspectWidth);
        assertEquals(5f, back.aspectHeight);
    }

    @Test
    void readsScenesSavedBeforeCustomShapes() throws IOException {
        SceneData scene = read("{\"camera\": {\"aspect\": \"WIDE\"}}");

        assertEquals("WIDE", scene.aspect);
        assertEquals(0f, scene.aspectWidth);
    }

    @Test
    void keepsObjectHeightAndStandsOlderObjectsOnTheFloor() throws IOException {
        SceneData scene = new SceneData();
        SceneData.Item lifted = new SceneData.Item();
        lifted.builtIn = "VASE";
        lifted.y = 1.25f;
        scene.objects.add(lifted);

        assertEquals(1.25f, read(SceneJson.write(scene)).objects.get(0).y);
        SceneData old = read("{\"objects\": [{\"kind\": \"MODEL\", \"builtIn\": \"VASE\", \"x\": 1, \"z\": 2}]}");
        assertEquals(0f, old.objects.get(0).y);
    }

    @Test
    void keepsGuideAndReadsTheOldThirdsSwitch() throws IOException {
        SceneData scene = new SceneData();
        scene.guide = "GOLDEN_SPIRAL";
        scene.guideTurn = 3;

        SceneData back = read(SceneJson.write(scene));

        assertEquals("GOLDEN_SPIRAL", back.guide);
        assertEquals(3, back.guideTurn);
        assertEquals("THIRDS", read("{\"camera\": {\"thirds\": true}}").guide);
        assertEquals("NONE", read("{\"camera\": {\"thirds\": false}}").guide);
    }

    @Test
    void keepsToneAndOpensOlderScenesUntoned() throws IOException {
        SceneData scene = new SceneData();
        scene.contrast = 25;
        scene.highlights = -40;
        scene.shadows = 30;
        scene.whites = 10;
        scene.blacks = -15;

        SceneData back = read(SceneJson.write(scene));

        assertEquals(25f, back.contrast);
        assertEquals(-40f, back.highlights);
        assertEquals(30f, back.shadows);
        assertEquals(10f, back.whites);
        assertEquals(-15f, back.blacks);
        SceneData old = read("{\"camera\": {\"exposure\": 1}}");
        assertEquals(0f, old.contrast);
        assertEquals(0f, old.blacks);
    }

    @Test
    void keepsApertureAndFocusAndDefaultsOlderScenes() throws IOException {
        SceneData scene = new SceneData();
        scene.aperture = 2.8f;
        scene.focusDistance = 3.4f;

        SceneData back = read(SceneJson.write(scene));

        assertEquals(2.8f, back.aperture);
        assertEquals(3.4f, back.focusDistance);
        SceneData old = read("{\"camera\": {\"focalLength\": 85}}");
        assertEquals(8f, old.aperture);
        assertEquals(9f, old.focusDistance);
    }

    @Test
    void keepsSavedViews() throws IOException {
        SceneData scene = new SceneData();
        SceneData.ViewItem view = new SceneData.ViewItem();
        view.name = "Hero \"close\"";
        view.position = new float[] {1, 2, 3};
        view.focalLength = 85;
        view.aspect = "STORY";
        scene.views.add(view);

        SceneData back = read(SceneJson.write(scene));

        assertEquals(1, back.views.size());
        assertEquals("Hero \"close\"", back.views.get(0).name);
        assertEquals(3f, back.views.get(0).position[2]);
        assertEquals(85f, back.views.get(0).focalLength);
        assertEquals("STORY", back.views.get(0).aspect);
    }

    @Test
    void keepsReflectorSurfaceAndReadsOlderLightsWithout() throws IOException {
        SceneData scene = new SceneData();
        SceneData.LightItem reflector = new SceneData.LightItem();
        reflector.equipment = "REFLECTOR";
        reflector.surface = "GOLD";
        scene.lights.add(reflector);

        SceneData back = read(SceneJson.write(scene));
        SceneData older = read("{\"lights\": [{\"equipment\": \"SOFTBOX\"}]}");

        assertEquals("GOLD", back.lights.get(0).surface);
        assertNull(older.lights.get(0).surface);
    }

    @Test
    void keepsEffectSettingsAndReadsOlderLayersWithout() throws IOException {
        SceneData scene = new SceneData();
        SceneData.LayerItem flare = new SceneData.LayerItem();
        flare.effect = "LENS_FLARE";
        flare.colourFilter = "";
        flare.settings = new float[] {40f, 250f};
        scene.layers.add(flare);

        SceneData back = read(SceneJson.write(scene));
        SceneData older = read("{\"layers\": [{\"effect\": \"VIGNETTE\", \"strength\": 0.5}]}");

        assertArrayEquals(new float[] {40f, 250f}, back.layers.get(0).settings);
        assertEquals(0, older.layers.get(0).settings.length);
    }

    @Test
    void keepsLocksAndOpensOlderScenesUnlocked() throws IOException {
        SceneData scene = new SceneData();
        SceneData.Item bust = new SceneData.Item();
        bust.locked = true;
        scene.objects.add(bust);
        SceneData.LightItem softbox = new SceneData.LightItem();
        softbox.equipment = "SOFTBOX";
        softbox.locked = true;
        scene.lights.add(softbox);

        SceneData back = read(SceneJson.write(scene));
        SceneData older = read("{\"objects\": [{\"kind\": \"MODEL\"}], \"lights\": [{\"equipment\": \"SOFTBOX\"}]}");

        assertTrue(back.objects.get(0).locked);
        assertTrue(back.lights.get(0).locked);
        assertFalse(older.objects.get(0).locked);
        assertFalse(older.lights.get(0).locked);
    }

    @Test
    void keepsNotesAndOpensOlderScenesWithout() throws IOException {
        SceneData scene = new SceneData();
        scene.title = "Café \"Kita\" 東京";
        scene.photographer = "Siti";
        scene.description = "Two lines\nof text";
        SceneData.CommentItem comment = new SceneData.CommentItem();
        comment.authorId = "local:3f2a9c1e-0000-4000-8000-000000000001";
        comment.author = "Pak Budi";
        comment.email = "budi@example.com";
        comment.written = "2026-11-19T14:05";
        comment.text = "Lower the key light";
        scene.comments.add(comment);

        SceneData back = read(SceneJson.write(scene));
        assertEquals("Café \"Kita\" 東京", back.title);
        assertEquals("Siti", back.photographer);
        assertNull(back.copyright);
        assertEquals("Two lines\nof text", back.description);
        assertEquals(1, back.comments.size());
        assertEquals("local:3f2a9c1e-0000-4000-8000-000000000001", back.comments.get(0).authorId);
        assertEquals("Pak Budi", back.comments.get(0).author);
        assertEquals("budi@example.com", back.comments.get(0).email);
        assertEquals("2026-11-19T14:05", back.comments.get(0).written);
        assertEquals("Lower the key light", back.comments.get(0).text);

        SceneData older = read("{\"notes\": {\"comments\": [{\"author\": \"A\", \"text\": \"Hi\"}]}}");
        assertNull(older.comments.get(0).email);
        assertNull(older.comments.get(0).authorId);
        older = read("{\"views\": []}");
        assertNull(older.title);
        assertTrue(older.comments.isEmpty());
    }

    @Test
    void keepsAViewsOwnLightsAndReadsOtherViewsAsShared() throws IOException {
        SceneData scene = new SceneData();
        SceneData.LightItem spot = new SceneData.LightItem();
        spot.equipment = "SPOTLIGHT";
        spot.stops = 1.5f;
        spot.kelvin = 3200;
        SceneData.ViewItem own = new SceneData.ViewItem();
        own.name = "Own";
        own.lights = new java.util.ArrayList<>(java.util.List.of(spot));
        SceneData.ViewItem shared = new SceneData.ViewItem();
        shared.name = "Shared";
        SceneData.ViewItem none = new SceneData.ViewItem();
        none.name = "Dark";
        none.lights = new java.util.ArrayList<>();
        scene.views.add(own);
        scene.views.add(shared);
        scene.views.add(none);

        SceneData back = read(SceneJson.write(scene));
        assertEquals(1, back.views.get(0).lights.size());
        SceneData.LightItem light = back.views.get(0).lights.get(0);
        assertEquals("SPOTLIGHT", light.equipment);
        assertEquals(1.5f, light.stops);
        assertEquals(3200f, light.kelvin);
        assertNull(back.views.get(1).lights);
        assertTrue(back.views.get(2).lights.isEmpty());

        assertNull(read("{\"views\": [{\"name\": \"Front\"}]}").views.get(0).lights);
    }
}
