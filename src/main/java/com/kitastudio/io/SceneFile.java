package com.kitastudio.io;

import com.jme3.plugins.json.Json;
import com.jme3.plugins.json.JsonArray;
import com.jme3.plugins.json.JsonElement;
import com.jme3.plugins.json.JsonObject;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.Locale;

/**
 * Reads and writes scenes as JSON files (the spec's scene format): readable in any text editor, which makes
 * them easy to check and fix. Writing is done by hand, because the scene is small; reading uses the JSON
 * reader that ships with the engine.
 */
public final class SceneFile {

    /** The file name ending for scenes. */
    public static final String EXTENSION = ".kita.json";
    private static final int VERSION = 1;

    private SceneFile() {
    }

    public static void save(SceneData scene, File file) throws IOException {
        StringBuilder json = new StringBuilder();
        json.append("{\n");
        json.append("  \"version\": ").append(VERSION).append(",\n");
        json.append("  \"camera\": {\n");
        json.append("    \"position\": ").append(numbers(scene.position)).append(",\n");
        json.append("    \"rotation\": ").append(numbers(scene.rotation)).append(",\n");
        json.append("    \"focalLength\": ").append(number(scene.focalLength)).append(",\n");
        json.append("    \"locked\": ").append(scene.locked).append(",\n");
        json.append("    \"exposure\": ").append(number(scene.exposure)).append(",\n");
        json.append("    \"whiteBalance\": ").append(number(scene.whiteBalance)).append(",\n");
        json.append("    \"aspect\": ").append(text(scene.aspect)).append(",\n");
        json.append("    \"thirds\": ").append(scene.thirds).append("\n");
        json.append("  },\n");
        json.append("  \"stage\": {\n");
        json.append("    \"premadeBackdrop\": ").append(text(scene.premadeBackdrop)).append(",\n");
        json.append("    \"backdropFile\": ").append(text(scene.backdropFile)).append(",\n");
        json.append("    \"floor\": ").append(scene.floor).append("\n");
        json.append("  },\n");

        json.append("  \"objects\": [");
        for (int i = 0; i < scene.objects.size(); i++) {
            SceneData.Item item = scene.objects.get(i);
            json.append(i == 0 ? "\n" : ",\n").append("    {")
                    .append("\"builtIn\": ").append(text(item.builtIn))
                    .append(", \"file\": ").append(text(item.file))
                    .append(", \"x\": ").append(number(item.x))
                    .append(", \"z\": ").append(number(item.z))
                    .append(", \"turn\": ").append(number(item.turn))
                    .append(", \"size\": ").append(number(item.size)).append("}");
        }
        json.append(scene.objects.isEmpty() ? "],\n" : "\n  ],\n");

        json.append("  \"lights\": [");
        for (int i = 0; i < scene.lights.size(); i++) {
            SceneData.LightItem light = scene.lights.get(i);
            json.append(i == 0 ? "\n" : ",\n").append("    {")
                    .append("\"equipment\": ").append(text(light.equipment))
                    .append(", \"shadows\": ").append(light.shadows)
                    .append(", \"angle\": ").append(number(light.angle))
                    .append(", \"height\": ").append(number(light.height))
                    .append(", \"distance\": ").append(number(light.distance))
                    .append(", \"stops\": ").append(number(light.stops))
                    .append(", \"kelvin\": ").append(number(light.kelvin))
                    .append(", \"size\": ").append(number(light.size)).append("}");
        }
        json.append(scene.lights.isEmpty() ? "],\n" : "\n  ],\n");

        json.append("  \"effects\": [");
        for (int i = 0; i < scene.effects.size(); i++) {
            SceneData.EffectItem effect = scene.effects.get(i);
            json.append(i == 0 ? "\n" : ",\n").append("    {")
                    .append("\"effect\": ").append(text(effect.effect))
                    .append(", \"on\": ").append(effect.on)
                    .append(", \"strength\": ").append(number(effect.strength)).append("}");
        }
        json.append(scene.effects.isEmpty() ? "]\n" : "\n  ]\n");
        json.append("}\n");

        Files.writeString(file.toPath(), json, StandardCharsets.UTF_8);
    }

    public static SceneData load(File file) throws IOException {
        JsonObject root;
        try (InputStream in = Files.newInputStream(file.toPath())) {
            root = Json.create().parse(in);
        } catch (RuntimeException e) {
            throw new IOException(file.getName() + " is not a readable scene file", e);
        }
        SceneData scene = new SceneData();

        JsonObject camera = root.getAsJsonObject("camera");
        if (camera != null) {
            scene.position = floats(camera.getAsJsonArray("position"), scene.position);
            scene.rotation = floats(camera.getAsJsonArray("rotation"), scene.rotation);
            scene.focalLength = number(camera, "focalLength", scene.focalLength);
            scene.locked = flag(camera, "locked", false);
            scene.exposure = number(camera, "exposure", 0);
            scene.whiteBalance = number(camera, "whiteBalance", scene.whiteBalance);
            scene.aspect = text(camera, "aspect", scene.aspect);
            scene.thirds = flag(camera, "thirds", false);
        }

        JsonObject stage = root.getAsJsonObject("stage");
        if (stage != null) {
            scene.premadeBackdrop = text(stage, "premadeBackdrop", null);
            scene.backdropFile = text(stage, "backdropFile", null);
            scene.floor = flag(stage, "floor", true);
        }

        for (JsonObject object : objects(root, "objects")) {
            SceneData.Item item = new SceneData.Item();
            item.builtIn = text(object, "builtIn", null);
            item.file = text(object, "file", null);
            item.x = number(object, "x", 0);
            item.z = number(object, "z", 0);
            item.turn = number(object, "turn", 0);
            item.size = number(object, "size", 1.8f);
            scene.objects.add(item);
        }
        for (JsonObject object : objects(root, "lights")) {
            SceneData.LightItem light = new SceneData.LightItem();
            light.equipment = text(object, "equipment", "SOFTBOX");
            light.shadows = flag(object, "shadows", true);
            light.angle = number(object, "angle", -45);
            light.height = number(object, "height", 3);
            light.distance = number(object, "distance", 4);
            light.stops = number(object, "stops", 0);
            light.kelvin = number(object, "kelvin", 5500);
            light.size = number(object, "size", 1);
            scene.lights.add(light);
        }
        for (JsonObject object : objects(root, "effects")) {
            SceneData.EffectItem effect = new SceneData.EffectItem();
            effect.effect = text(object, "effect", "");
            effect.on = flag(object, "on", false);
            effect.strength = number(object, "strength", 0.5f);
            scene.effects.add(effect);
        }
        return scene;
    }

    // ----- Writing helpers -----

    private static String number(float value) {
        return String.format(Locale.ROOT, "%.4f", value);
    }

    private static String numbers(float[] values) {
        StringBuilder list = new StringBuilder("[");
        for (int i = 0; i < values.length; i++) {
            list.append(i == 0 ? "" : ", ").append(number(values[i]));
        }
        return list.append("]").toString();
    }

    // A JSON string with quotes, backslashes and control characters escaped, or null.
    private static String text(String value) {
        if (value == null) {
            // Written as an empty string rather than JSON null, which the engine's reader handles poorly.
            return "\"\"";
        }
        StringBuilder quoted = new StringBuilder("\"");
        for (char c : value.toCharArray()) {
            switch (c) {
                case '"' -> quoted.append("\\\"");
                case '\\' -> quoted.append("\\\\");
                case '\n' -> quoted.append("\\n");
                case '\r' -> quoted.append("\\r");
                case '\t' -> quoted.append("\\t");
                default -> {
                    if (c < 0x20) {
                        quoted.append(String.format("\\u%04x", (int) c));
                    } else {
                        quoted.append(c);
                    }
                }
            }
        }
        return quoted.append('"').toString();
    }

    // ----- Reading helpers: a missing or empty value gives the fallback -----

    private static boolean present(JsonObject object, String key) {
        return object.has(key) && object.get(key) != null;
    }

    private static float number(JsonObject object, String key, float fallback) {
        return present(object, key) && object.getAsJsonPrimitive(key).isNumber()
                ? object.get(key).getAsFloat() : fallback;
    }

    private static boolean flag(JsonObject object, String key, boolean fallback) {
        return present(object, key) && object.getAsJsonPrimitive(key).isBoolean()
                ? object.get(key).getAsBoolean() : fallback;
    }

    private static String text(JsonObject object, String key, String fallback) {
        if (!present(object, key) || !object.getAsJsonPrimitive(key).isString()) {
            return fallback;
        }
        String value = object.get(key).getAsString();
        return value.isEmpty() ? fallback : value;
    }

    private static float[] floats(JsonArray array, float[] fallback) {
        if (array == null || array.size() != fallback.length) {
            return fallback;
        }
        float[] values = new float[array.size()];
        for (int i = 0; i < values.length; i++) {
            values[i] = array.get(i).getAsFloat();
        }
        return values;
    }

    private static java.util.List<JsonObject> objects(JsonObject root, String key) {
        java.util.List<JsonObject> list = new java.util.ArrayList<>();
        JsonArray array = root.has(key) ? root.getAsJsonArray(key) : null;
        if (array != null) {
            for (JsonElement element : array) {
                list.add(element.getAsJsonObject());
            }
        }
        return list;
    }
}
