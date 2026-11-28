package com.kitastudio.io;

import com.jme3.plugins.json.Json;
import com.jme3.plugins.json.JsonObject;
import com.kitastudio.ui.ThemePalette;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.prefs.BackingStoreException;
import java.util.prefs.Preferences;
import java.util.stream.Stream;

/** Themes the user saved on this computer: one .kitatheme JSON file each, plus which one is in use. */
public final class ThemeLibrary {

    private static final Logger LOG = Logger.getLogger(ThemeLibrary.class.getName());
    static final String EXTENSION = ".kitatheme";
    private static final String PREFS = "KitaStudioTheme";
    private static final String ACTIVE = "active";
    private static final int VERSION = 1;

    private final Path folder;

    public ThemeLibrary(Path folder) {
        this.folder = folder;
    }

    public static ThemeLibrary forUser() {
        return new ThemeLibrary(LookLibrary.userDataFolder().resolve("themes"));
    }

    /** Sorted by name; unreadable files are skipped. */
    public List<ThemePalette> list() {
        List<ThemePalette> themes = new ArrayList<>();
        if (!Files.isDirectory(folder)) {
            return themes;
        }
        try (Stream<Path> files = Files.list(folder)) {
            for (Path file : files.filter(each -> each.getFileName().toString().endsWith(EXTENSION)).toList()) {
                try {
                    themes.add(read(file));
                } catch (IOException e) {
                    LOG.log(Level.WARNING, "Skipped theme " + file.getFileName(), e);
                }
            }
        } catch (IOException e) {
            LOG.log(Level.WARNING, "Could not list themes", e);
        }
        themes.sort(Comparator.comparing((ThemePalette theme) -> theme.name, String.CASE_INSENSITIVE_ORDER));
        return themes;
    }

    /** A theme with the same file stem is replaced. Light, Dark and Black cannot be saved. */
    public void save(ThemePalette theme) throws IOException {
        String stripped = theme.name == null ? "" : theme.name.strip();
        if (stripped.equalsIgnoreCase("Light") || stripped.equalsIgnoreCase("Dark")
                || stripped.equalsIgnoreCase("Black")) {
            throw new IOException("Light, Dark and Black are built in");
        }
        Files.createDirectories(folder);
        Path target = folder.resolve(fileName(theme.name));
        Path partial = folder.resolve(target.getFileName() + ".part");
        Files.writeString(partial, write(theme), StandardCharsets.UTF_8);
        try {
            Files.move(partial, target, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
        } catch (AtomicMoveNotSupportedException e) {
            Files.move(partial, target, StandardCopyOption.REPLACE_EXISTING);
        }
    }

    public void delete(String name) throws IOException {
        Files.deleteIfExists(folder.resolve(fileName(name)));
    }

    public boolean exists(String name) {
        return Files.isRegularFile(folder.resolve(fileName(name)));
    }

    /** The palette to paint with. An unusable stored id is replaced with Light. */
    public ThemePalette loadActive() {
        String stored = Preferences.userRoot().node(PREFS).get(ACTIVE, null);
        String id = resolveActive(stored, list());
        if (stored == null || !stored.equals(id)) {
            LOG.warning("Theme \"" + stored + "\" is not available; using Light");
            storeActive("light");
            return ThemePalette.light();
        }
        ThemePalette builtin = ThemePalette.builtin(id);
        if (builtin != null) {
            return builtin;
        }
        for (ThemePalette theme : list()) {
            if (theme.id.equals(id)) {
                return theme;
            }
        }
        storeActive("light");
        return ThemePalette.light();
    }

    public void storeActive(String id) {
        try {
            Preferences node = Preferences.userRoot().node(PREFS);
            node.put(ACTIVE, id);
            node.flush();
        } catch (BackingStoreException e) {
            LOG.log(Level.WARNING, "Could not remember the theme", e);
        }
    }

    /**
     * Which id to use. Built-ins win. A custom id is kept only when {@code custom} contains that stem.
     * Anything else, including null, is Light.
     */
    static String resolveActive(String storedId, List<ThemePalette> custom) {
        if ("light".equals(storedId) || "dark".equals(storedId) || "black".equals(storedId)) {
            return storedId;
        }
        if (storedId != null) {
            for (ThemePalette theme : custom) {
                if (storedId.equals(theme.id)) {
                    return storedId;
                }
            }
        }
        return "light";
    }

    private static String fileName(String name) {
        return LookLibrary.safeStem(name, "_theme") + EXTENSION;
    }

    private static String write(ThemePalette theme) {
        return "{\n"
                + "  \"version\": " + VERSION + ",\n"
                + "  \"name\": " + quote(theme.name.strip()) + ",\n"
                + "  \"canvas\": \"" + ThemePalette.hex(theme.canvas) + "\",\n"
                + "  \"surface\": \"" + ThemePalette.hex(theme.surface) + "\",\n"
                + "  \"ink\": \"" + ThemePalette.hex(theme.ink) + "\",\n"
                + "  \"muted\": \"" + ThemePalette.hex(theme.muted) + "\",\n"
                + "  \"soft\": \"" + ThemePalette.hex(theme.soft) + "\",\n"
                + "  \"accent\": \"" + ThemePalette.hex(theme.accent) + "\"\n"
                + "}\n";
    }

    private ThemePalette read(Path file) throws IOException {
        String fileName = file.getFileName().toString();
        String stem = fileName.substring(0, fileName.length() - EXTENSION.length());
        try (InputStream in = Files.newInputStream(file)) {
            JsonObject root = Json.create().parse(in);
            int version = root.get("version") == null ? -1 : Math.round(root.get("version").getAsFloat());
            if (version != VERSION) {
                throw new IOException(fileName + " is not a version " + VERSION + " theme");
            }
            String name = root.get("name") == null ? "" : root.get("name").getAsString();
            if (name.isBlank()) {
                name = stem;
            }
            ThemePalette theme = ThemePalette.custom(name, colour(root, "canvas"), colour(root, "surface"),
                    colour(root, "ink"), colour(root, "muted"), colour(root, "soft"), colour(root, "accent"));
            return stem.equals(theme.id) ? theme : theme.withId(stem);
        } catch (IOException e) {
            throw e;
        } catch (RuntimeException e) {
            throw new IOException(fileName + " is not a readable theme", e);
        }
    }

    private static int colour(JsonObject root, String key) throws IOException {
        if (root.get(key) == null) {
            throw new IOException("Missing " + key);
        }
        String text = root.get(key).getAsString();
        if (text == null || !text.matches("#[0-9A-Fa-f]{6}")) {
            throw new IOException(key + " must look like #B154F9");
        }
        return Integer.parseInt(text.substring(1), 16);
    }

    private static String quote(String value) {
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
                        quoted.append(String.format(Locale.ROOT, "\\u%04x", (int) c));
                    } else {
                        quoted.append(c);
                    }
                }
            }
        }
        return quoted.append('"').toString();
    }
}
