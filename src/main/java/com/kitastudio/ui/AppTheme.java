package com.kitastudio.ui;

import com.kitastudio.io.LookLibrary;
import com.kitastudio.io.ThemeLibrary;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

/** The palette in use for this run. Windows ask {@link #onChange} to repaint after a switch. */
public final class AppTheme {

    private static final ThemeLibrary LIBRARY = ThemeLibrary.forUser();
    private static final List<Runnable> LISTENERS = new CopyOnWriteArrayList<>();
    private static ThemePalette current = ThemePalette.light();
    private static String currentId = "light";

    private AppTheme() {
    }

    public static ThemePalette current() {
        return current;
    }

    public static String currentId() {
        return currentId;
    }

    /** Once, before the first Swing or Lemur window. */
    public static void installFromDisk() {
        ThemePalette palette = LIBRARY.loadActive();
        current = palette;
        currentId = palette.id;
    }

    public static void useBuiltin(String id) {
        ThemePalette palette = ThemePalette.builtin(id);
        if (palette == null) {
            palette = ThemePalette.light();
        }
        LIBRARY.storeActive(palette.id);
        current = palette;
        currentId = palette.id;
        notifyListeners();
    }

    /** {@code palette} is already on disk. The stored id is its file stem. */
    public static void useCustom(ThemePalette palette) {
        String id = palette.id != null ? palette.id : LookLibrary.safeStem(palette.name, "_theme");
        LIBRARY.storeActive(id);
        current = palette.id.equals(id) ? palette : palette.withId(id);
        currentId = id;
        notifyListeners();
    }

    public static void onChange(Runnable listener) {
        LISTENERS.add(listener);
    }

    public static void removeOnChange(Runnable listener) {
        LISTENERS.remove(listener);
    }

    private static void notifyListeners() {
        for (Runnable listener : LISTENERS) {
            listener.run();
        }
    }
}
