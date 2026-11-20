package com.kitastudio.io;

import static java.nio.charset.StandardCharsets.UTF_8;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.File;
import java.io.IOException;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class SceneFileTest {

    @TempDir
    Path folder;

    // A scene package as someone else might hand it over: the mimetype, scene.json and any extra entries.
    private File pack(String sceneJson, String... extraEntries) throws IOException {
        File file = folder.resolve("shared.kitas").toFile();
        try (OutputStream out = Files.newOutputStream(file.toPath()); ZipOutputStream zip = new ZipOutputStream(out)) {
            zip.putNextEntry(new ZipEntry("mimetype"));
            zip.write("application/vnd.kitastudio.scene+zip".getBytes(UTF_8));
            zip.putNextEntry(new ZipEntry("scene.json"));
            zip.write(sceneJson.getBytes(UTF_8));
            for (String entry : extraEntries) {
                zip.putNextEntry(new ZipEntry(entry));
                zip.write(new byte[] {1, 2, 3});
            }
        }
        return file;
    }

    @Test
    void dropsPathsThatPointOutsideThePackage() throws IOException {
        Path secret = Files.writeString(folder.resolve("secret.png"), "private");
        String json = "{\"objects\": ["
                + "{\"kind\": \"CUTOUT\", \"file\": \"" + secret.toString().replace("\\", "\\\\") + "\"},"
                + "{\"kind\": \"MODEL\", \"file\": \"../../../../etc/passwd\"},"
                + "{\"kind\": \"MODEL\", \"file\": \"assets/models/0/head.glb\"}],"
                + "\"stage\": {\"backdropFile\": \"" + secret.toString().replace("\\", "\\\\") + "\"}}";

        SceneData scene = SceneFile.load(pack(json, "assets/models/0/head.glb"));

        assertNull(scene.objects.get(0).file);
        assertNull(scene.objects.get(1).file);
        assertNotNull(scene.objects.get(2).file);
        assertTrue(scene.objects.get(2).file.endsWith("head.glb"));
        assertNull(scene.backdropFile);
    }

    @Test
    void refusesEntriesThatWouldUnpackOutsideItsFolder() throws IOException {
        File file = pack("{}", "../../escaped.txt");

        assertThrows(IOException.class, () -> SceneFile.load(file));
    }

    @Test
    void reportsValuesOfTheWrongKindAsAnUnreadableFile() throws IOException {
        File file = pack("{\"camera\": \"not an object\", \"objects\": [{\"x\": \"far\"}]}");

        assertThrows(IOException.class, () -> SceneFile.load(file));
    }

    @Test
    void keepsLocksWhenSaved() throws IOException {
        SceneData scene = new SceneData();
        SceneData.Item bust = new SceneData.Item();
        bust.builtIn = "MARBLE_BUST";
        bust.locked = true;
        scene.objects.add(bust);
        File file = folder.resolve("mine.kitas").toFile();

        SceneFile.save(scene, null, file);

        assertTrue(SceneFile.load(file).objects.get(0).locked);
    }

    @Test
    void keepsNotesAndCommentsWhenSaved() throws IOException {
        SceneData scene = new SceneData();
        scene.title = "Morning portrait";
        scene.copyright = "© 2026 Siti";
        SceneData.CommentItem comment = new SceneData.CommentItem();
        comment.author = "Pak Budi";
        comment.email = "budi@example.com";
        comment.written = "2026-11-19T14:05";
        comment.text = "Lower the key light";
        scene.comments.add(comment);
        File file = folder.resolve("noted.kitas").toFile();

        SceneFile.save(scene, null, file);
        SceneData back = SceneFile.load(file);

        assertEquals("Morning portrait", back.title);
        assertEquals("© 2026 Siti", back.copyright);
        assertEquals(1, back.comments.size());
        assertEquals("Pak Budi", back.comments.get(0).author);
        assertEquals("budi@example.com", back.comments.get(0).email);
        assertEquals("Lower the key light", back.comments.get(0).text);
    }

    @Test
    void storesAModelUsedSeveralTimesOnce() throws IOException {
        Path model = Files.writeString(folder.resolve("chair.gltf"),
                "{\"buffers\": [{\"uri\": \"chair.bin\"}], \"images\": [{\"uri\": \"wood.png\"}]}");
        Files.write(folder.resolve("chair.bin"), new byte[4096]);
        Files.write(folder.resolve("wood.png"), new byte[4096]);
        Path picture = Files.write(folder.resolve("cat.png"), new byte[4096]);
        SceneData scene = new SceneData();
        for (int i = 0; i < 3; i++) {
            SceneData.Item chair = new SceneData.Item();
            chair.file = model.toString();
            chair.x = i;
            scene.objects.add(chair);
        }
        for (int i = 0; i < 2; i++) {
            SceneData.Item cutout = new SceneData.Item();
            cutout.kind = "CUTOUT";
            cutout.file = picture.toString();
            scene.objects.add(cutout);
        }
        File file = folder.resolve("chairs.kitas").toFile();

        SceneFile.save(scene, null, file);

        try (java.util.zip.ZipFile zip = new java.util.zip.ZipFile(file)) {
            assertEquals(4, zip.stream().filter(entry -> entry.getName().startsWith("assets/")).count());
        }
        SceneData back = SceneFile.load(file);
        assertEquals(5, back.objects.size());
        assertEquals(back.objects.get(0).file, back.objects.get(2).file);
        assertEquals(back.objects.get(3).file, back.objects.get(4).file);
        assertEquals(2f, back.objects.get(2).x);
    }

    @Test
    void carriesLutsSoTheSceneOpensWithoutTheOriginal() throws IOException {
        Path original = Files.writeString(folder.resolve("Film.cube"), "LUT_3D_SIZE 2\n");
        SceneData scene = new SceneData();
        for (int i = 0; i < 2; i++) {
            SceneData.LayerItem layer = new SceneData.LayerItem();
            layer.effect = "";
            layer.colourFilter = "";
            layer.lut = original.toString();
            scene.layers.add(layer);
        }
        File file = folder.resolve("graded.kitas").toFile();

        SceneFile.save(scene, null, file);
        Files.delete(original);
        SceneData back = SceneFile.load(file);

        assertEquals(original.toString(), scene.layers.get(0).lut);
        assertEquals(back.layers.get(0).lut, back.layers.get(1).lut);
        assertEquals("LUT_3D_SIZE 2\n", Files.readString(Path.of(back.layers.get(0).lut)));
    }

    @Test
    void marksALutTheSceneDoesNotCarryAsMissing() throws IOException {
        File file = pack("{\"layers\": [{\"lut\": \"assets/luts/0/gone.cube\"}]}");

        assertEquals("", SceneFile.load(file).layers.get(0).lut);
    }
}
