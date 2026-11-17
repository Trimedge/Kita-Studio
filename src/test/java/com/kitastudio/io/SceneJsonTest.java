package com.kitastudio.io;

import static java.nio.charset.StandardCharsets.UTF_8;
import static org.junit.jupiter.api.Assertions.assertEquals;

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
}
