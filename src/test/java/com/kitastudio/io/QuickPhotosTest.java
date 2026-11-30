package com.kitastudio.io;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.time.LocalDateTime;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class QuickPhotosTest {

    private static final LocalDateTime NOW = LocalDateTime.of(2026, 11, 28, 9, 5, 3);

    @TempDir
    File temp;

    @Test
    void namesTheFileAfterTheTimeAndCreatesTheFolder() throws IOException {
        File folder = new File(temp, "Pictures/KitaStudio");
        File file = QuickPhotos.nextFile(folder, NOW);
        assertEquals("kita-studio-2026-11-28-090503.png", file.getName());
        assertTrue(folder.isDirectory());
    }

    @Test
    void numbersPhotosTakenInTheSameSecond() throws IOException {
        File first = QuickPhotos.nextFile(temp, NOW);
        Files.createFile(first.toPath());
        File second = QuickPhotos.nextFile(temp, NOW);
        assertEquals("kita-studio-2026-11-28-090503 (2).png", second.getName());
        Files.createFile(second.toPath());
        assertEquals("kita-studio-2026-11-28-090503 (3).png", QuickPhotos.nextFile(temp, NOW).getName());
    }

    @Test
    void failsWhenTheFolderIsAFile() throws IOException {
        File notAFolder = new File(temp, "KitaStudio");
        Files.createFile(notAFolder.toPath());
        assertThrows(IOException.class, () -> QuickPhotos.nextFile(notAFolder, NOW));
    }
}
