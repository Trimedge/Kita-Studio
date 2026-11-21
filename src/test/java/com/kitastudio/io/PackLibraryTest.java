package com.kitastudio.io;

import static java.nio.charset.StandardCharsets.UTF_8;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.File;
import java.io.IOException;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class PackLibraryTest {

    @TempDir
    Path temp;

    private File zip(String name, Map<String, String> entries) throws IOException {
        File file = temp.resolve(name).toFile();
        try (OutputStream out = Files.newOutputStream(file.toPath()); ZipOutputStream zip = new ZipOutputStream(out)) {
            for (Map.Entry<String, String> entry : entries.entrySet()) {
                zip.putNextEntry(new ZipEntry(entry.getKey()));
                zip.write(entry.getValue().getBytes(UTF_8));
                zip.closeEntry();
            }
        }
        return file;
    }

    @Test
    void installsAPackAndKeepsOnlyItsOwnFiles() throws IOException {
        PackLibrary library = new PackLibrary(temp.resolve("packs"));
        String manifest = """
                {"format": 1, "name": "Moody portraits", "author": "Siti",
                 "models": [{"name": "Chair", "file": "models/chair.glb"},
                            {"name": "Escape", "file": "../../secret.glb"},
                            {"name": "Script", "file": "models/run.sh"}],
                 "backdrops": [{"file": "backdrops/brick.jpg"}],
                 "lightingSetups": [{"name": "Low key", "lights": [{"equipment": "SPOTLIGHT", "stops": -1}]}],
                 "looks": [{"file": "looks/teal.kitalook"}]}
                """;
        // Zipped as a folder, so everything sits one level down.
        File file = zip("moody.kitapack", Map.of(
                "moody/pack.json", manifest,
                "moody/models/chair.glb", "glb",
                "moody/models/run.sh", "echo",
                "moody/backdrops/brick.jpg", "jpg",
                "moody/looks/teal.kitalook", "{\"layers\": [{\"lut\": \"luts/teal.cube\"}, {\"lut\": \"../x.cube\"}]}",
                "moody/luts/teal.cube", "cube"));

        PackData pack = library.install(file);

        assertEquals("Moody portraits", pack.name);
        assertEquals("Siti", pack.author);
        assertEquals(List.of("Chair"), pack.models.stream().map(item -> item.name).toList());
        assertTrue(Files.isRegularFile(Path.of(pack.models.get(0).file)));
        assertTrue(PackLibrary.contains(pack, new File(pack.models.get(0).file)));
        assertEquals("brick.jpg", pack.backdrops.get(0).name);
        assertEquals(-1f, pack.setups.get(0).lights.get(0).stops);
        assertEquals("teal", pack.looks.get(0).name);
        assertTrue(Path.of(pack.looks.get(0).layers.get(0).lut).startsWith(pack.folder));
        assertEquals("", pack.looks.get(0).layers.get(1).lut);
        assertEquals(List.of("Moody portraits"),
                library.list(new ArrayList<>()).stream().map(each -> each.name).toList());
    }

    @Test
    void addingAgainReplacesAndRemovingDeletes() throws IOException {
        PackLibrary library = new PackLibrary(temp.resolve("packs"));
        library.install(zip("a.zip", Map.of("pack.json", "{\"name\": \"Set\", \"description\": \"old\"}")));
        PackData pack = library.install(zip("b.zip", Map.of("pack.json", "{\"name\": \"Set\", \"description\": \"new\"}")));

        List<PackData> all = library.list(new ArrayList<>());
        assertEquals(1, all.size());
        assertEquals("new", all.get(0).description);

        library.remove(pack);
        assertFalse(Files.exists(pack.folder));
        assertTrue(library.list(new ArrayList<>()).isEmpty());
    }

    @Test
    void refusesBrokenPacksAndLeavesNothingBehind() throws IOException {
        Path folder = temp.resolve("packs");
        PackLibrary library = new PackLibrary(folder);

        assertThrows(IOException.class, () -> library.install(zip("none.zip", Map.of("readme.txt", "hi"))));
        assertThrows(IOException.class, () -> library.install(zip("newer.zip",
                Map.of("pack.json", "{\"format\": 2, \"name\": \"Future\"}"))));
        assertThrows(IOException.class, () -> library.install(zip("unsafe.zip",
                Map.of("pack.json", "{}", "../outside.txt", "x"))));
        Files.writeString(temp.resolve("not-a-zip.kitapack"), "text");
        assertThrows(IOException.class, () -> library.install(temp.resolve("not-a-zip.kitapack").toFile()));

        assertFalse(Files.exists(temp.resolve("outside.txt")));
        try (var left = Files.list(folder)) {
            assertEquals(0, left.count());
        }
    }

    @Test
    void listsReadablePacksAndNamesTheBrokenOnes() throws IOException {
        Path folder = temp.resolve("packs");
        Files.createDirectories(folder.resolve("good"));
        Files.writeString(folder.resolve("good/pack.json"), "{\"name\": \"Good\"}");
        Files.createDirectories(folder.resolve("broken"));
        Files.writeString(folder.resolve("broken/pack.json"), "{not json");
        Files.createDirectories(folder.resolve("empty"));
        List<String> problems = new ArrayList<>();

        List<PackData> packs = new PackLibrary(folder).list(problems);

        assertEquals(List.of("Good"), packs.stream().map(pack -> pack.name).toList());
        assertEquals(List.of("broken", "empty"), problems.stream().sorted().toList());
    }
}
