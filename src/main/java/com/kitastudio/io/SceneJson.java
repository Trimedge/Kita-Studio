package com.kitastudio.io;

import com.jme3.plugins.json.Json;
import com.jme3.plugins.json.JsonArray;
import com.jme3.plugins.json.JsonElement;
import com.jme3.plugins.json.JsonObject;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Locale;

/** Writes and reads scene.json and saved looks by hand; reading uses the JSON reader that ships with the engine. */
public final class SceneJson {

    private static final int VERSION = 1;
    // Version of pack.json; packs with a higher number are refused, not half read.
    private static final int PACK_FORMAT = 1;

    private SceneJson() {
    }

    /** Without the save time, so snapshots of the same scene are equal (used by undo). */
    public static String snapshot(SceneData scene) {
        return write(scene, "");
    }

    public static SceneData fromSnapshot(String snapshot) throws IOException {
        return read(new ByteArrayInputStream(snapshot.getBytes(StandardCharsets.UTF_8)));
    }

    static String write(SceneData scene) {
        return write(scene, Instant.now().toString());
    }

    private static String write(SceneData scene, String savedAt) {
        StringBuilder json = new StringBuilder();
        json.append("{\n");
        json.append("  \"version\": ").append(VERSION).append(",\n");
        json.append("  \"app\": \"Kita Studio\",\n");
        json.append("  \"saved\": ").append(text(savedAt)).append(",\n");
        json.append("  \"camera\": {\n");
        json.append("    \"position\": ").append(numbers(scene.position)).append(",\n");
        json.append("    \"rotation\": ").append(numbers(scene.rotation)).append(",\n");
        json.append("    \"focalLength\": ").append(number(scene.focalLength)).append(",\n");
        json.append("    \"aperture\": ").append(number(scene.aperture)).append(",\n");
        json.append("    \"focusDistance\": ").append(number(scene.focusDistance)).append(",\n");
        json.append("    \"locked\": ").append(scene.locked).append(",\n");
        json.append("    \"exposure\": ").append(number(scene.exposure)).append(",\n");
        json.append("    \"whiteBalance\": ").append(number(scene.whiteBalance)).append(",\n");
        json.append("    \"contrast\": ").append(number(scene.contrast)).append(",\n");
        json.append("    \"highlights\": ").append(number(scene.highlights)).append(",\n");
        json.append("    \"shadows\": ").append(number(scene.shadows)).append(",\n");
        json.append("    \"whites\": ").append(number(scene.whites)).append(",\n");
        json.append("    \"blacks\": ").append(number(scene.blacks)).append(",\n");
        json.append("    \"aspect\": ").append(text(scene.aspect)).append(",\n");
        json.append("    \"aspectWidth\": ").append(number(scene.aspectWidth)).append(",\n");
        json.append("    \"aspectHeight\": ").append(number(scene.aspectHeight)).append(",\n");
        json.append("    \"guide\": ").append(text(scene.guide)).append(",\n");
        json.append("    \"guideTurn\": ").append(scene.guideTurn).append("\n");
        json.append("  },\n");
        json.append("  \"stage\": {\n");
        json.append("    \"premadeBackdrop\": ").append(text(scene.premadeBackdrop)).append(",\n");
        json.append("    \"backdropFile\": ").append(text(scene.backdropFile)).append(",\n");
        json.append("    \"floor\": ").append(scene.floor).append(",\n");
        json.append("    \"setKind\": ").append(text(scene.setKind)).append(",\n");
        json.append("    \"setName\": ").append(text(scene.setName)).append(",\n");
        json.append("    \"setColour\": ").append(numbers(scene.setColour)).append(",\n");
        json.append("    \"setFile\": ").append(text(scene.setFile)).append(",\n");
        json.append("    \"setPlacement\": ").append(numbers(new float[] {scene.setX, scene.setZ, scene.setTurn,
                scene.setScale})).append("\n");
        json.append("  },\n");

        json.append("  \"objects\": [");
        for (int i = 0; i < scene.objects.size(); i++) {
            SceneData.Item item = scene.objects.get(i);
            json.append(i == 0 ? "\n" : ",\n").append("    {")
                    .append("\"kind\": ").append(text(item.kind))
                    .append(", \"builtIn\": ").append(text(item.builtIn))
                    .append(", \"file\": ").append(text(item.file))
                    .append(", \"text\": ").append(text(item.text))
                    .append(", \"colour\": ").append(numbers(item.colour))
                    .append(", \"x\": ").append(number(item.x))
                    .append(", \"y\": ").append(number(item.y))
                    .append(", \"z\": ").append(number(item.z))
                    .append(", \"turn\": ").append(number(item.turn))
                    .append(", \"size\": ").append(number(item.size))
                    .append(", \"locked\": ").append(item.locked).append("}");
        }
        json.append(scene.objects.isEmpty() ? "],\n" : "\n  ],\n");

        json.append("  \"lights\": [");
        for (int i = 0; i < scene.lights.size(); i++) {
            json.append(i == 0 ? "\n" : ",\n").append("    ").append(lightJson(scene.lights.get(i)));
        }
        json.append(scene.lights.isEmpty() ? "],\n" : "\n  ],\n");

        appendLayers(json, scene.layers);
        json.append(",\n");

        json.append("  \"views\": [");
        for (int i = 0; i < scene.views.size(); i++) {
            SceneData.ViewItem view = scene.views.get(i);
            json.append(i == 0 ? "\n" : ",\n").append("    {")
                    .append("\"name\": ").append(text(view.name))
                    .append(", \"position\": ").append(numbers(view.position))
                    .append(", \"rotation\": ").append(numbers(view.rotation))
                    .append(", \"focalLength\": ").append(number(view.focalLength))
                    .append(", \"aspect\": ").append(text(view.aspect))
                    .append(", \"aspectWidth\": ").append(number(view.aspectWidth))
                    .append(", \"aspectHeight\": ").append(number(view.aspectHeight));
            if (view.lights != null) {
                json.append(", \"lights\": [");
                for (int j = 0; j < view.lights.size(); j++) {
                    json.append(j == 0 ? "" : ", ").append(lightJson(view.lights.get(j)));
                }
                json.append("]");
            }
            json.append("}");
        }
        json.append(scene.views.isEmpty() ? "],\n" : "\n  ],\n");

        json.append("  \"notes\": {\n");
        json.append("    \"title\": ").append(text(scene.title)).append(",\n");
        json.append("    \"photographer\": ").append(text(scene.photographer)).append(",\n");
        json.append("    \"copyright\": ").append(text(scene.copyright)).append(",\n");
        json.append("    \"description\": ").append(text(scene.description)).append(",\n");
        json.append("    \"comments\": [");
        for (int i = 0; i < scene.comments.size(); i++) {
            SceneData.CommentItem comment = scene.comments.get(i);
            json.append(i == 0 ? "\n" : ",\n").append("      {")
                    .append("\"authorId\": ").append(text(comment.authorId))
                    .append(", \"author\": ").append(text(comment.author))
                    .append(", \"email\": ").append(text(comment.email))
                    .append(", \"written\": ").append(text(comment.written))
                    .append(", \"text\": ").append(text(comment.text)).append("}");
        }
        json.append(scene.comments.isEmpty() ? "]\n" : "\n    ]\n");
        json.append("  }\n");
        json.append("}\n");

        return json.toString();
    }

    private static String lightJson(SceneData.LightItem light) {
        return "{\"equipment\": " + text(light.equipment)
                + ", \"shadows\": " + light.shadows
                + ", \"angle\": " + number(light.angle)
                + ", \"height\": " + number(light.height)
                + ", \"distance\": " + number(light.distance)
                + ", \"stops\": " + number(light.stops)
                + ", \"kelvin\": " + number(light.kelvin)
                + ", \"size\": " + number(light.size)
                + ", \"surface\": " + text(light.surface)
                + ", \"locked\": " + light.locked + "}";
    }

    // Scene files can come from anyone: any malformed value is reported as an unreadable file.
    static SceneData read(InputStream in) throws IOException {
        try {
            return fromJson(Json.create().parse(in));
        } catch (RuntimeException e) {
            throw new IOException("scene.json is not readable", e);
        }
    }

    private static SceneData fromJson(JsonObject root) {
        SceneData scene = new SceneData();

        JsonObject camera = root.getAsJsonObject("camera");
        if (camera != null) {
            scene.position = floats(camera.getAsJsonArray("position"), scene.position);
            scene.rotation = floats(camera.getAsJsonArray("rotation"), scene.rotation);
            scene.focalLength = number(camera, "focalLength", scene.focalLength);
            // Older scenes: f/8, focused on a new scene's subject distance.
            scene.aperture = number(camera, "aperture", scene.aperture);
            scene.focusDistance = number(camera, "focusDistance", scene.focusDistance);
            scene.locked = flag(camera, "locked", false);
            scene.exposure = number(camera, "exposure", 0);
            scene.whiteBalance = number(camera, "whiteBalance", scene.whiteBalance);
            scene.contrast = number(camera, "contrast", 0);
            scene.highlights = number(camera, "highlights", 0);
            scene.shadows = number(camera, "shadows", 0);
            scene.whites = number(camera, "whites", 0);
            scene.blacks = number(camera, "blacks", 0);
            scene.aspect = text(camera, "aspect", scene.aspect);
            scene.aspectWidth = number(camera, "aspectWidth", 0);
            scene.aspectHeight = number(camera, "aspectHeight", 0);
            // Older scenes only had "thirds": true.
            boolean thirds = flag(camera, "thirds", false);
            scene.guide = text(camera, "guide", thirds ? "THIRDS" : "NONE");
            scene.guideTurn = Math.round(number(camera, "guideTurn", 0));
        }

        JsonObject stage = root.getAsJsonObject("stage");
        if (stage != null) {
            scene.premadeBackdrop = text(stage, "premadeBackdrop", null);
            scene.backdropFile = text(stage, "backdropFile", null);
            scene.floor = flag(stage, "floor", true);
            scene.setKind = text(stage, "setKind", "NONE");
            scene.setName = text(stage, "setName", null);
            scene.setColour = floats(stage.has("setColour") ? stage.getAsJsonArray("setColour") : null,
                    scene.setColour);
            scene.setFile = text(stage, "setFile", null);
            float[] place = floats(stage.has("setPlacement") ? stage.getAsJsonArray("setPlacement") : null,
                    new float[] {0, 0, 0, 1});
            scene.setX = place[0];
            scene.setZ = place[1];
            scene.setTurn = place[2];
            scene.setScale = place[3];
        }

        for (JsonObject object : objects(root, "objects")) {
            SceneData.Item item = new SceneData.Item();
            item.kind = text(object, "kind", "MODEL");
            item.builtIn = text(object, "builtIn", null);
            item.file = text(object, "file", null);
            item.text = text(object, "text", null);
            item.colour = floats(object.has("colour") ? object.getAsJsonArray("colour") : null, item.colour);
            item.x = number(object, "x", 0);
            item.y = number(object, "y", 0);
            item.z = number(object, "z", 0);
            item.turn = number(object, "turn", 0);
            item.size = number(object, "size", 1.8f);
            item.locked = flag(object, "locked", false);
            scene.objects.add(item);
        }
        for (JsonObject object : objects(root, "lights")) {
            scene.lights.add(readLight(object));
        }
        scene.layers.addAll(readLayers(root));
        for (JsonObject object : objects(root, "views")) {
            SceneData.ViewItem view = new SceneData.ViewItem();
            view.name = text(object, "name", null);
            view.position = floats(object.has("position") ? object.getAsJsonArray("position") : null, view.position);
            view.rotation = floats(object.has("rotation") ? object.getAsJsonArray("rotation") : null, view.rotation);
            view.focalLength = number(object, "focalLength", view.focalLength);
            view.aspect = text(object, "aspect", view.aspect);
            view.aspectWidth = number(object, "aspectWidth", 0);
            view.aspectHeight = number(object, "aspectHeight", 0);
            // Missing: the view uses the shared lights; an empty list is own lights, none of them.
            if (object.has("lights")) {
                view.lights = new java.util.ArrayList<>();
                for (JsonObject light : objects(object, "lights")) {
                    view.lights.add(readLight(light));
                }
            }
            scene.views.add(view);
        }
        JsonObject notes = root.getAsJsonObject("notes");
        if (notes != null) {
            scene.title = text(notes, "title", null);
            scene.photographer = text(notes, "photographer", null);
            scene.copyright = text(notes, "copyright", null);
            scene.description = text(notes, "description", null);
            for (JsonObject object : objects(notes, "comments")) {
                SceneData.CommentItem comment = new SceneData.CommentItem();
                comment.authorId = text(object, "authorId", null);
                comment.author = text(object, "author", null);
                comment.email = text(object, "email", null);
                comment.written = text(object, "written", null);
                comment.text = text(object, "text", null);
                if (comment.text != null) {
                    scene.comments.add(comment);
                }
            }
        }
        return scene;
    }

    private static SceneData.LightItem readLight(JsonObject object) {
        SceneData.LightItem light = new SceneData.LightItem();
        light.equipment = text(object, "equipment", "SOFTBOX");
        light.shadows = flag(object, "shadows", true);
        light.angle = number(object, "angle", -45);
        light.height = number(object, "height", 3);
        light.distance = number(object, "distance", 4);
        light.stops = number(object, "stops", 0);
        light.kelvin = number(object, "kelvin", 5500);
        light.size = number(object, "size", 1);
        light.surface = text(object, "surface", null);
        light.locked = flag(object, "locked", false);
        return light;
    }

    static String writeLook(LookData look) {
        StringBuilder json = new StringBuilder();
        json.append("{\n");
        json.append("  \"version\": ").append(VERSION).append(",\n");
        json.append("  \"app\": \"Kita Studio\",\n");
        json.append("  \"name\": ").append(text(look.name)).append(",\n");
        json.append("  \"tone\": {")
                .append("\"contrast\": ").append(number(look.contrast))
                .append(", \"highlights\": ").append(number(look.highlights))
                .append(", \"shadows\": ").append(number(look.shadows))
                .append(", \"whites\": ").append(number(look.whites))
                .append(", \"blacks\": ").append(number(look.blacks)).append("},\n");
        appendLayers(json, look.layers);
        json.append("\n}\n");
        return json.toString();
    }

    static LookData readLook(InputStream in, String fallbackName) throws IOException {
        try {
            JsonObject root = Json.create().parse(in);
            LookData look = new LookData();
            look.name = text(root, "name", fallbackName);
            JsonObject tone = root.getAsJsonObject("tone");
            if (tone != null) {
                look.contrast = number(tone, "contrast", 0);
                look.highlights = number(tone, "highlights", 0);
                look.shadows = number(tone, "shadows", 0);
                look.whites = number(tone, "whites", 0);
                look.blacks = number(tone, "blacks", 0);
            }
            look.layers.addAll(readLayers(root));
            return look;
        } catch (RuntimeException e) {
            throw new IOException(fallbackName + " is not a readable look", e);
        }
    }

    /** File paths stay as written (relative to the pack); {@code PackLibrary} checks and resolves them. */
    static PackData readPack(InputStream in, String fallbackName) throws IOException {
        try {
            JsonObject root = Json.create().parse(in);
            int format = Math.round(number(root, "format", PACK_FORMAT));
            if (format > PACK_FORMAT) {
                throw new IOException(fallbackName + " was made for a newer Kita Studio");
            }
            PackData pack = new PackData();
            pack.name = text(root, "name", fallbackName);
            pack.author = text(root, "author", null);
            pack.description = text(root, "description", null);
            readPackItems(root, "models", "Model", pack.models);
            readPackItems(root, "backdrops", "Backdrop", pack.backdrops);
            readPackItems(root, "sets", "3D set", pack.sets);
            for (JsonObject object : objects(root, "lightingSetups")) {
                PackData.Setup setup = new PackData.Setup();
                setup.name = text(object, "name", "Lighting setup");
                setup.description = text(object, "description", null);
                for (JsonObject light : objects(object, "lights")) {
                    setup.lights.add(readLight(light));
                }
                pack.setups.add(setup);
            }
            for (JsonObject object : objects(root, "looks")) {
                String file = text(object, "file", null);
                if (file != null) {
                    pack.lookFiles.add(file);
                }
            }
            return pack;
        } catch (RuntimeException e) {
            throw new IOException(fallbackName + ": pack.json is not readable", e);
        }
    }

    // Entries without a file are left out; a missing name becomes the file's name.
    private static void readPackItems(JsonObject root, String key, String fallbackName,
                                      java.util.List<PackData.Item> items) {
        for (JsonObject object : objects(root, key)) {
            PackData.Item item = new PackData.Item();
            item.file = text(object, "file", null);
            if (item.file == null) {
                continue;
            }
            String fileName = item.file.substring(item.file.lastIndexOf('/') + 1);
            item.name = text(object, "name", fileName.isEmpty() ? fallbackName : fileName);
            items.add(item);
        }
    }

    /** {@code pack}'s files and look files must already be paths inside the pack. */
    static String writePack(PackData pack) {
        StringBuilder json = new StringBuilder("{\n");
        json.append("  \"format\": ").append(PACK_FORMAT).append(",\n");
        json.append("  \"name\": ").append(text(pack.name)).append(",\n");
        json.append("  \"author\": ").append(text(pack.author)).append(",\n");
        json.append("  \"description\": ").append(text(pack.description)).append(",\n");
        appendPackItems(json, "models", pack.models);
        appendPackItems(json, "backdrops", pack.backdrops);
        appendPackItems(json, "sets", pack.sets);
        json.append("  \"lightingSetups\": [");
        for (int i = 0; i < pack.setups.size(); i++) {
            PackData.Setup setup = pack.setups.get(i);
            json.append(i == 0 ? "\n" : ",\n").append("    {\"name\": ").append(text(setup.name))
                    .append(", \"description\": ").append(text(setup.description)).append(", \"lights\": [");
            for (int j = 0; j < setup.lights.size(); j++) {
                json.append(j == 0 ? "" : ", ").append(lightJson(setup.lights.get(j)));
            }
            json.append("]}");
        }
        json.append(pack.setups.isEmpty() ? "],\n" : "\n  ],\n");
        json.append("  \"looks\": [");
        for (int i = 0; i < pack.lookFiles.size(); i++) {
            json.append(i == 0 ? "\n" : ",\n").append("    {\"file\": ").append(text(pack.lookFiles.get(i)))
                    .append("}");
        }
        json.append(pack.lookFiles.isEmpty() ? "]\n" : "\n  ]\n");
        json.append("}\n");
        return json.toString();
    }

    private static void appendPackItems(StringBuilder json, String key, java.util.List<PackData.Item> items) {
        json.append("  \"").append(key).append("\": [");
        for (int i = 0; i < items.size(); i++) {
            PackData.Item item = items.get(i);
            json.append(i == 0 ? "\n" : ",\n").append("    {\"name\": ").append(text(item.name))
                    .append(", \"file\": ").append(text(item.file)).append("}");
        }
        json.append(items.isEmpty() ? "],\n" : "\n  ],\n");
    }

    // Without a line break after the closing bracket.
    private static void appendLayers(StringBuilder json, java.util.List<SceneData.LayerItem> layers) {
        json.append("  \"layers\": [");
        for (int i = 0; i < layers.size(); i++) {
            SceneData.LayerItem layer = layers.get(i);
            json.append(i == 0 ? "\n" : ",\n").append("    {")
                    .append("\"effect\": ").append(text(layer.effect))
                    .append(", \"colourFilter\": ").append(text(layer.colourFilter))
                    .append(", \"lut\": ").append(text(layer.lut))
                    .append(", \"visible\": ").append(layer.visible)
                    .append(", \"colour\": ").append(numbers(layer.colour))
                    .append(", \"strength\": ").append(number(layer.strength))
                    .append(", \"settings\": ").append(numbers(layer.settings)).append("}");
        }
        json.append(layers.isEmpty() ? "]" : "\n  ]");
    }

    private static java.util.List<SceneData.LayerItem> readLayers(JsonObject root) {
        java.util.List<SceneData.LayerItem> layers = new java.util.ArrayList<>();
        for (JsonObject object : objects(root, "layers")) {
            SceneData.LayerItem layer = new SceneData.LayerItem();
            layer.effect = text(object, "effect", "");
            layer.colourFilter = text(object, "colourFilter", "");
            // Missing in scenes from before LUTs.
            layer.lut = text(object, "lut", null);
            layer.visible = flag(object, "visible", true);
            layer.strength = number(object, "strength", 0.5f);
            layer.colour = floats(object.has("colour") ? object.getAsJsonArray("colour") : null, layer.colour);
            layer.settings = allFloats(object.has("settings") ? object.getAsJsonArray("settings") : null);
            layers.add(layer);
        }
        return layers;
    }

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

    private static String text(String value) {
        if (value == null) {
            // The engine's reader handles JSON null poorly.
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

    // None when missing (older scenes).
    private static float[] allFloats(JsonArray array) {
        if (array == null) {
            return new float[0];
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
