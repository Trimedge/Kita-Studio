package com.kitastudio.io;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

/** Where tray-mode photos go (Pictures/KitaStudio) and what they are called. */
public final class QuickPhotos {

    private static final DateTimeFormatter STAMP = DateTimeFormatter.ofPattern("yyyy-MM-dd-HHmmss");

    private QuickPhotos() {
    }

    public static File folder() {
        return Path.of(System.getProperty("user.home"), "Pictures", "KitaStudio").toFile();
    }

    /** Creates {@code folder} if needed; returns a file name that is not taken yet. */
    public static File nextFile(File folder, LocalDateTime now) throws IOException {
        Files.createDirectories(folder.toPath());
        String stamp = "kita-studio-" + STAMP.format(now);
        File file = new File(folder, stamp + ".png");
        for (int copy = 2; file.exists(); copy++) {
            file = new File(folder, stamp + " (" + copy + ").png");
        }
        return file;
    }
}
