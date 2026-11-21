package com.kitastudio.io;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class PackWriterTest {

    @TempDir
    Path temp;

    private static PackData.Item item(String name, Path file) {
        PackData.Item item = new PackData.Item();
        item.name = name;
        item.file = file.toString();
        return item;
    }

    private Path file(String path, String content) throws IOException {
        Path file = temp.resolve(path);
        Files.createDirectories(file.getParent());
        Files.writeString(file, content);
        return file;
    }

    @Test
    void writesAPackThatInstallsWithEveryFileItNeeds() throws IOException {
        Path gltf = file("chair/chair.gltf",
                "{\"buffers\": [{\"uri\": \"chair.bin\"}], \"images\": [{\"uri\": \"wood.png\"}]}");
        file("chair/chair.bin", "bin");
        file("chair/wood.png", "png");
        Path lut = file("grades/teal.cube", "cube");

        PackData pack = new PackData();
        pack.name = "  Moody  ";
        pack.author = " ";
        pack.models.add(item("Chair", gltf));
        // Two pictures with the same file name from different folders.
        pack.backdrops.add(item("Brick", file("a/wall.jpg", "1")));
        pack.backdrops.add(item("Stone", file("b/wall.jpg", "2")));
        PackData.Setup setup = new PackData.Setup();
        setup.name = "Low key";
        SceneData.LightItem light = new SceneData.LightItem();
        light.equipment = "SPOTLIGHT";
        light.stops = -1;
        setup.lights.add(light);
        pack.setups.add(setup);
        LookData look = new LookData();
        look.name = "Teal";
        look.contrast = 20;
        SceneData.LayerItem layer = new SceneData.LayerItem();
        layer.lut = lut.toString();
        look.layers.add(layer);
        pack.looks.add(look);

        Path target = temp.resolve("out/moody.kitapack");
        Files.createDirectories(target.getParent());
        PackWriter.write(pack, target.toFile());
        PackData back = new PackLibrary(temp.resolve("packs")).install(target.toFile());

        assertEquals("Moody", back.name);
        assertEquals(null, back.author);
        Path chair = Path.of(back.models.get(0).file);
        assertTrue(Files.isRegularFile(chair.resolveSibling("chair.bin")));
        assertTrue(Files.isRegularFile(chair.resolveSibling("wood.png")));
        assertEquals(2, back.backdrops.size());
        assertNotEquals(back.backdrops.get(0).file, back.backdrops.get(1).file);
        assertEquals("2", Files.readString(Path.of(back.backdrops.get(1).file)));
        assertEquals(-1f, back.setups.get(0).lights.get(0).stops);
        assertEquals(20f, back.looks.get(0).contrast);
        Path packedLut = Path.of(back.looks.get(0).layers.get(0).lut);
        assertTrue(packedLut.startsWith(back.folder));
        assertEquals("cube", Files.readString(packedLut));
    }

    @Test
    void refusesWhatItCannotWriteAndLeavesNoFile() throws IOException {
        Path target = temp.resolve("broken.kitapack");
        PackData unnamed = new PackData();
        assertThrows(IOException.class, () -> PackWriter.write(unnamed, target.toFile()));

        PackData missing = new PackData();
        missing.name = "Missing";
        missing.models.add(item("Gone", temp.resolve("gone.glb")));
        assertThrows(IOException.class, () -> PackWriter.write(missing, target.toFile()));

        PackData lostLut = new PackData();
        lostLut.name = "Lost LUT";
        LookData look = new LookData();
        look.name = "Teal";
        SceneData.LayerItem layer = new SceneData.LayerItem();
        layer.lut = temp.resolve("nowhere.cube").toString();
        look.layers.add(layer);
        lostLut.looks.add(look);
        assertThrows(IOException.class, () -> PackWriter.write(lostLut, target.toFile()));

        try (var left = Files.list(temp)) {
            assertEquals(0, left.count());
        }
    }
}
