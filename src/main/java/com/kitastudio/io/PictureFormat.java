package com.kitastudio.io;

import java.io.File;
import java.util.Locale;
import java.util.Set;

/** The picture file types the studio can export. */
public enum PictureFormat {
    PNG("PNG", "png"),
    JPG("JPG", "jpg", "jpeg");

    private final String displayName;
    private final String[] extensions;

    PictureFormat(String displayName, String... extensions) {
        this.displayName = displayName;
        this.extensions = extensions;
    }

    public String getDisplayName() {
        return displayName;
    }

    public String getExtension() {
        return extensions[0];
    }

    public String[] getExtensions() {
        return extensions.clone();
    }

    /** Keeps one of our extensions (shoot.JPEG stays), swaps another format's, otherwise adds it. */
    public File withExtension(File chosen) {
        String name = chosen.getName();
        if (endsWithAny(name, extensions)) {
            return chosen;
        }
        for (PictureFormat other : values()) {
            for (String extension : other.extensions) {
                if (endsWith(name, extension)) {
                    String stem = name.substring(0, name.length() - extension.length() - 1);
                    return new File(chosen.getParentFile(), stem + "." + getExtension());
                }
            }
        }
        return new File(chosen.getParentFile(), name + "." + getExtension());
    }

    /** "stem - view name.ext", with " (2)"… if {@code taken} (lower-case) has it; adds the result to {@code taken}. */
    public File fileForView(File chosen, String viewName, Set<String> taken) {
        File named = withExtension(chosen);
        String name = named.getName();
        int dot = name.lastIndexOf('.');
        String stem = name.substring(0, dot);
        String ending = name.substring(dot);

        // Characters Windows or macOS refuse in file names become dashes.
        String clean = viewName.replaceAll("[\\\\/:*?\"<>|\\p{Cntrl}]", "-").strip();
        if (clean.isEmpty()) {
            clean = "View";
        }
        String candidate = stem + " - " + clean;
        // Lower case: Windows and macOS file names are case-insensitive.
        for (int n = 2; taken.contains(candidate.toLowerCase(Locale.ROOT)); n++) {
            candidate = stem + " - " + clean + " (" + n + ")";
        }
        taken.add(candidate.toLowerCase(Locale.ROOT));
        return new File(named.getParentFile(), candidate + ending);
    }

    private static boolean endsWithAny(String name, String[] extensions) {
        for (String extension : extensions) {
            if (endsWith(name, extension)) {
                return true;
            }
        }
        return false;
    }

    private static boolean endsWith(String name, String extension) {
        return name.toLowerCase(Locale.ROOT).endsWith("." + extension);
    }
}
