package com.kitastudio.io;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class LookLibraryTest {

    @TempDir
    Path temp;

    private static LookData look(String name, String lut) {
        LookData look = new LookData();
        look.name = name;
        look.contrast = 20;
        SceneData.LayerItem grain = new SceneData.LayerItem();
        grain.effect = "FILM_GRAIN";
        grain.colourFilter = "";
        grain.strength = 0.3f;
        grain.settings = new float[] {2};
        look.layers.add(grain);
        if (lut != null) {
            SceneData.LayerItem table = new SceneData.LayerItem();
            table.effect = "";
            table.colourFilter = "";
            table.lut = lut;
            table.strength = 0.8f;
            look.layers.add(table);
        }
        return look;
    }

    @Test
    void keepsItsOwnCopyOfTheLutSoTheOriginalCanGo() throws IOException {
        Path original = Files.writeString(temp.resolve("Teal.cube"), "LUT_3D_SIZE 2\n");
        LookLibrary library = new LookLibrary(temp.resolve("looks"));

        library.save(look("Moody film", original.toString()));
        Files.delete(original);
        LookData back = library.list().get(0);

        assertEquals("Moody film", back.name);
        assertEquals(20f, back.contrast);
        assertEquals(2, back.layers.size());
        assertEquals("FILM_GRAIN", back.layers.get(0).effect);
        assertEquals(2f, back.layers.get(0).settings[0]);
        Path copy = Path.of(back.layers.get(1).lut);
        assertTrue(copy.startsWith(temp.resolve("looks")));
        assertEquals("LUT_3D_SIZE 2\n", Files.readString(copy));
        assertEquals(0.8f, back.layers.get(1).strength);
    }

    @Test
    void savingUnderTheSameNameReplacesTheLook() throws IOException {
        LookLibrary library = new LookLibrary(temp.resolve("looks"));
        library.save(look("Warm", null));
        LookData second = look("warm", null);
        second.contrast = -10;

        library.save(second);

        List<LookData> looks = library.list();
        assertEquals(1, looks.size());
        assertEquals(-10f, looks.get(0).contrast);
    }

    @Test
    void deletingALookOnlyRemovesLutsNoOtherLookUses() throws IOException {
        Path shared = Files.writeString(temp.resolve("shared.cube"), "shared");
        Path own = Files.writeString(temp.resolve("own.cube"), "own");
        LookLibrary library = new LookLibrary(temp.resolve("looks"));
        library.save(look("One", shared.toString()));
        LookData two = look("Two", shared.toString());
        SceneData.LayerItem extra = two.layers.get(1).copy();
        extra.lut = own.toString();
        two.layers.add(extra);
        library.save(two);

        library.delete("Two");

        LookData one = library.list().get(0);
        assertTrue(Files.isRegularFile(Path.of(one.layers.get(1).lut)));
        try (var files = Files.list(temp.resolve("looks").resolve("luts"))) {
            assertEquals(1, files.count());
        }
        assertFalse(library.exists("Two"));
    }

    @Test
    void reportsALutCopyThatPointsOutsideTheLibraryAsMissing() throws IOException {
        Path looks = Files.createDirectories(temp.resolve("looks"));
        Files.writeString(temp.resolve("secret.cube"), "private");
        Files.writeString(looks.resolve("sneaky.kitalook"),
                "{\"name\": \"Sneaky\", \"layers\": [{\"lut\": \"../secret.cube\"}]}");

        assertEquals("", new LookLibrary(looks).list().get(0).layers.get(0).lut);
    }

    @Test
    void makesSafeFileNames() {
        assertEquals("teal _ orange.kitalook", LookLibrary.fileName("Teal / Orange"));
        assertEquals("con_look.kitalook", LookLibrary.fileName("CON"));
        assertNotEquals(LookLibrary.fileName("a"), LookLibrary.fileName("b"));
    }
}
