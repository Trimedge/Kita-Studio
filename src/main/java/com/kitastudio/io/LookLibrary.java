package com.kitastudio.io;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.HexFormat;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.stream.Stream;

/** The user's saved looks: one .kitalook (JSON) file each, with copies of their LUTs in a shared luts folder. */
public final class LookLibrary {

    private static final Logger LOG = Logger.getLogger(LookLibrary.class.getName());
    public static final String EXTENSION = ".kitalook";
    private static final String LUTS = "luts";
    private static final int MAX_NAME = 60;
    private static final Set<String> WINDOWS_RESERVED = Set.of("con", "prn", "aux", "nul",
            "com1", "com2", "com3", "com4", "com5", "com6", "com7", "com8", "com9",
            "lpt1", "lpt2", "lpt3", "lpt4", "lpt5", "lpt6", "lpt7", "lpt8", "lpt9");

    private final Path folder;

    public LookLibrary(Path folder) {
        this.folder = folder;
    }

    /** In the per-user application data folder (see {@link #userDataFolder()}). */
    public static LookLibrary forUser() {
        return new LookLibrary(userDataFolder().resolve("looks"));
    }

    /** %APPDATA% on Windows, Application Support on macOS, otherwise $XDG_DATA_HOME (or ~/.local/share). */
    static Path userDataFolder() {
        String os = System.getProperty("os.name", "").toLowerCase(Locale.ROOT);
        Path home = Path.of(System.getProperty("user.home"));
        if (os.contains("win")) {
            String appData = System.getenv("APPDATA");
            return (appData == null ? home.resolve("AppData").resolve("Roaming") : Path.of(appData))
                    .resolve("Kita Studio");
        }
        if (os.contains("mac")) {
            return home.resolve("Library").resolve("Application Support").resolve("Kita Studio");
        }
        String xdg = System.getenv("XDG_DATA_HOME");
        return (xdg == null || xdg.isBlank() ? home.resolve(".local").resolve("share") : Path.of(xdg))
                .resolve("kita-studio");
    }

    /** Sorted by name; unreadable files are skipped, so one broken look does not hide the others. */
    public List<LookData> list() {
        List<LookData> looks = new ArrayList<>();
        if (!Files.isDirectory(folder)) {
            return looks;
        }
        try (Stream<Path> files = Files.list(folder)) {
            for (Path file : files.filter(each -> each.getFileName().toString().endsWith(EXTENSION)).toList()) {
                try {
                    looks.add(read(file));
                } catch (IOException e) {
                    LOG.log(Level.WARNING, "Skipped look " + file.getFileName(), e);
                }
            }
        } catch (IOException e) {
            LOG.log(Level.WARNING, "Could not list looks", e);
        }
        looks.sort(Comparator.comparing((LookData look) -> look.name, String.CASE_INSENSITIVE_ORDER));
        return looks;
    }

    /** A look with the same name (ignoring case and unusable characters) is replaced. */
    public void save(LookData look) throws IOException {
        Path luts = folder.resolve(LUTS);
        Files.createDirectories(luts);
        LookData stored = new LookData();
        stored.name = look.name;
        stored.contrast = look.contrast;
        stored.highlights = look.highlights;
        stored.shadows = look.shadows;
        stored.whites = look.whites;
        stored.blacks = look.blacks;
        for (SceneData.LayerItem layer : look.layers) {
            SceneData.LayerItem copy = layer.copy();
            if (copy.lut != null && !copy.lut.isEmpty()) {
                copy.lut = LUTS + "/" + keepLut(Path.of(copy.lut), luts);
            }
            stored.layers.add(copy);
        }
        Path target = folder.resolve(fileName(look.name));
        Path partial = folder.resolve(target.getFileName() + ".part");
        Files.writeString(partial, SceneJson.writeLook(stored), StandardCharsets.UTF_8);
        try {
            Files.move(partial, target, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
        } catch (AtomicMoveNotSupportedException e) {
            Files.move(partial, target, StandardCopyOption.REPLACE_EXISTING);
        }
        removeUnusedLuts();
    }

    public void delete(String name) throws IOException {
        Files.deleteIfExists(folder.resolve(fileName(name)));
        removeUnusedLuts();
    }

    /** Whether saving under {@code name} would replace an existing look. */
    public boolean exists(String name) {
        return Files.isRegularFile(folder.resolve(fileName(name)));
    }

    static String fileName(String name) {
        return safeStem(name, "_look") + EXTENSION;
    }

    /** A lower-case name usable as a file name on every system; {@code suffix} rescues blank and reserved names. */
    public static String safeStem(String name, String suffix) {
        String stem = name.strip().replaceAll("[^\\p{L}\\p{N} _-]", "_");
        if (stem.length() > MAX_NAME) {
            stem = stem.substring(0, MAX_NAME);
        }
        stem = stem.strip();
        if (stem.isEmpty() || WINDOWS_RESERVED.contains(stem.toLowerCase(Locale.ROOT))) {
            stem = stem + suffix;
        }
        return stem.toLowerCase(Locale.ROOT);
    }

    private LookData read(Path file) throws IOException {
        String fallback = file.getFileName().toString();
        fallback = fallback.substring(0, fallback.length() - EXTENSION.length());
        LookData look;
        try (InputStream in = Files.newInputStream(file)) {
            look = SceneJson.readLook(in, fallback);
        }
        for (SceneData.LayerItem layer : look.layers) {
            if (layer.lut != null) {
                Path resolved = folder.resolve(layer.lut).normalize();
                // Empty marks a missing copy, so applying the look reports it.
                layer.lut = resolved.startsWith(folder.resolve(LUTS))
                        && Files.isRegularFile(resolved, LinkOption.NOFOLLOW_LINKS) ? resolved.toString() : "";
            }
        }
        return look;
    }

    // Named by content, so the same table saved from two places is kept once.
    private static String keepLut(Path source, Path luts) throws IOException {
        byte[] bytes = Files.readAllBytes(source);
        String name = hash(bytes) + "-" + source.getFileName().toString().replaceAll("[^\\p{L}\\p{N}._-]", "_");
        Path copy = luts.resolve(name);
        if (!Files.isRegularFile(copy)) {
            Files.write(copy, bytes);
        }
        return name;
    }

    private void removeUnusedLuts() throws IOException {
        Path luts = folder.resolve(LUTS);
        if (!Files.isDirectory(luts)) {
            return;
        }
        Set<String> used = new HashSet<>();
        for (LookData look : list()) {
            for (SceneData.LayerItem layer : look.layers) {
                if (layer.lut != null && !layer.lut.isEmpty()) {
                    used.add(new File(layer.lut).getName());
                }
            }
        }
        try (Stream<Path> files = Files.list(luts)) {
            for (Path file : files.toList()) {
                if (!used.contains(file.getFileName().toString())) {
                    Files.deleteIfExists(file);
                }
            }
        }
    }

    private static String hash(byte[] bytes) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(bytes);
            return HexFormat.of().formatHex(digest, 0, 6);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("Every Java has SHA-256", e);
        }
    }
}
