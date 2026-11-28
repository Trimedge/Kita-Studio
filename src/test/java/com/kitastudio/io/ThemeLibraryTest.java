package com.kitastudio.io;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.kitastudio.ui.ThemePalette;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ThemeLibraryTest {

    @TempDir
    Path temp;

    @Test
    void saveThenListReturnsTheColours() throws IOException {
        ThemeLibrary library = new ThemeLibrary(temp);
        ThemePalette theme = ThemePalette.custom("Plum", 0x1C1C1E, 0x2C2C2E, 0xF2F2F2, 0x9A9AA0, 0x3A3A3C, 0xC77DFA);
        library.save(theme);
        List<ThemePalette> listed = library.list();
        assertEquals(1, listed.size());
        ThemePalette read = listed.get(0);
        assertEquals("Plum", read.name);
        assertEquals(theme.canvas, read.canvas);
        assertEquals(theme.surface, read.surface);
        assertEquals(theme.ink, read.ink);
        assertEquals(theme.muted, read.muted);
        assertEquals(theme.soft, read.soft);
        assertEquals(theme.accent, read.accent);
    }

    @Test
    void builtInNameIsRejected() throws IOException {
        ThemeLibrary library = new ThemeLibrary(temp);
        ThemePalette light = ThemePalette.custom("Light", 0x111111, 0x222222, 0x333333, 0x444444, 0x555555, 0x666666);
        IOException error = assertThrows(IOException.class, () -> library.save(light));
        assertEquals("Light, Dark and Black are built in", error.getMessage());
        assertEquals(0, Files.list(temp).count());
    }

    @Test
    void newerVersionIsSkipped() throws IOException {
        Files.writeString(temp.resolve("plum.kitatheme"), """
                { "version": 2, "name": "Plum", "canvas": "#112233", "surface": "#112233",
                  "ink": "#112233", "muted": "#112233", "soft": "#112233", "accent": "#112233" }
                """);
        assertTrue(new ThemeLibrary(temp).list().isEmpty());
    }

    @Test
    void resolveActiveFallsBackToLight() {
        ThemePalette plum = ThemePalette.custom("Plum", 0x1C1C1E, 0x2C2C2E, 0xF2F2F2, 0x9A9AA0, 0x3A3A3C, 0xC77DFA);
        List<ThemePalette> custom = List.of(plum);
        assertEquals("light", ThemeLibrary.resolveActive(null, custom));
        assertEquals("light", ThemeLibrary.resolveActive("nope", custom));
        assertEquals("dark", ThemeLibrary.resolveActive("dark", custom));
        assertEquals(plum.id, ThemeLibrary.resolveActive(plum.id, custom));
        assertEquals("light", ThemeLibrary.resolveActive("missing", custom));
    }
}
