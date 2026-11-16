package com.kitastudio.io;

import com.jme3.plugins.json.Json;
import com.jme3.plugins.json.JsonArray;
import com.jme3.plugins.json.JsonElement;
import com.jme3.plugins.json.JsonObject;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * Finds every file a 3D model needs, so a scene package can carry a copy of each: the model file itself,
 * plus a glTF model's data (.bin) and texture files, or an OBJ model's material (.mtl) and texture files.
 * Paths are relative to the model's folder. Files outside that folder (paths starting with "..") are
 * left out, because they could not be put back in the same place relative to the model.
 */
final class SceneAssets {

    private SceneAssets() {
    }

    /** The model file and the files it uses, as paths relative to the model's folder, with "/" separators. */
    static List<String> filesFor(File model) throws IOException {
        Set<String> files = new LinkedHashSet<>();
        files.add(model.getName());
        String name = model.getName().toLowerCase();
        if (name.endsWith(".gltf")) {
            addGltfFiles(model, files);
        } else if (name.endsWith(".obj")) {
            addObjFiles(model, files);
        }
        // A .glb keeps its data and textures inside the one file.
        List<String> safe = new ArrayList<>();
        for (String file : files) {
            Path relative = Path.of(file).normalize();
            if (!relative.isAbsolute() && !relative.startsWith("..")
                    && Files.isRegularFile(model.toPath().resolveSibling(relative))) {
                safe.add(relative.toString().replace(File.separatorChar, '/'));
            }
        }
        return safe;
    }

    // glTF lists its other files as "uri" entries under "buffers" and "images". Embedded data
    // ("data:..." uris) is already inside the .gltf file.
    private static void addGltfFiles(File model, Set<String> files) throws IOException {
        JsonObject root;
        try (InputStream in = Files.newInputStream(model.toPath())) {
            root = Json.create().parse(in);
        } catch (RuntimeException e) {
            throw new IOException(model.getName() + " is not a readable glTF file", e);
        }
        for (String list : new String[] {"buffers", "images"}) {
            JsonArray entries = root.has(list) ? root.getAsJsonArray(list) : null;
            if (entries == null) {
                continue;
            }
            for (JsonElement entry : entries) {
                JsonObject object = entry.getAsJsonObject();
                if (object.has("uri")) {
                    String uri = object.get("uri").getAsString();
                    if (!uri.startsWith("data:")) {
                        // Uris are web-style: spaces are written as %20 and so on.
                        files.add(URLDecoder.decode(uri.replace("+", "%2B"), StandardCharsets.UTF_8));
                    }
                }
            }
        }
    }

    // OBJ names its material files on "mtllib" lines; a material file names its pictures on "map_..." lines
    // (and a few others). The file name is the last word on the line; any words before it are options.
    private static void addObjFiles(File model, Set<String> files) throws IOException {
        for (String line : Files.readAllLines(model.toPath(), StandardCharsets.UTF_8)) {
            String trimmed = line.trim();
            if (trimmed.startsWith("mtllib ")) {
                String materials = trimmed.substring("mtllib ".length()).trim();
                files.add(materials);
                File materialFile = model.toPath().resolveSibling(materials).toFile();
                if (materialFile.isFile()) {
                    addMaterialPictures(materials, materialFile, files);
                }
            }
        }
    }

    private static void addMaterialPictures(String materialPath, File materialFile, Set<String> files)
            throws IOException {
        // Pictures are found relative to the material file's folder.
        Path folder = Path.of(materialPath).getParent();
        for (String line : Files.readAllLines(materialFile.toPath(), StandardCharsets.UTF_8)) {
            String[] words = line.trim().split("\\s+");
            String keyword = words[0].toLowerCase();
            boolean picture = keyword.startsWith("map_") || keyword.equals("bump") || keyword.equals("disp")
                    || keyword.equals("decal") || keyword.equals("norm") || keyword.equals("refl");
            if (picture && words.length > 1) {
                String picturePath = words[words.length - 1];
                files.add(folder == null ? picturePath : folder.resolve(picturePath).toString());
            }
        }
    }
}
