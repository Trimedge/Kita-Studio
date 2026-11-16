package com.kitastudio.io;

import com.jme3.system.AppSettings;
import java.awt.DisplayMode;
import java.awt.GraphicsEnvironment;
import java.io.File;
import java.util.ArrayList;
import java.util.List;
import java.util.prefs.BackingStoreException;
import java.util.prefs.Preferences;

/**
 * Saves and loads the studio's settings (window size, full screen, vertical sync, quality) between runs.
 * The launch window and the studio's own Settings dock both use this, so they always agree.
 * The engine's AppSettings stores them in Java Preferences, a small per-user store Java provides.
 */
public final class SettingsStore {

    /** Window sizes on offer; the docks and a usable 3D view need at least 1280 x 720. */
    public static final int[][] WINDOW_SIZES = {{1280, 720}, {1600, 900}, {1920, 1080}, {2560, 1440}};

    private static final String PREFERENCES_KEY = "KitaStudio";
    private static final String RECENT_KEY = "KitaStudioRecent";
    private static final int MAX_RECENT = 6;

    private SettingsStore() {
    }

    /** The engine's defaults, then the choices saved last time, then the studio's fixed settings. */
    public static AppSettings load() {
        AppSettings settings = new AppSettings(true);
        settings.setResolution(1280, 720);
        settings.setVSync(true);
        try {
            settings.load(PREFERENCES_KEY);
        } catch (BackingStoreException e) {
            System.err.println("Could not read settings: " + e.getMessage());
        }
        settings.setTitle("Kita Studio");
        // The logo in the title bar and taskbar.
        settings.setIcons(com.kitastudio.ui.Logo.windowIcons());
        // The docks rearrange themselves, so the window may be resized freely.
        settings.setResizable(true);
        // On Linux Wayland desktops, run the window through XWayland, where keyboard focus and mouse-look
        // are more reliable. Has no effect on Windows or macOS.
        settings.setX11PlatformPreferred(true);
        return settings;
    }

    public static void save(AppSettings settings) {
        try {
            settings.save(PREFERENCES_KEY);
        } catch (BackingStoreException e) {
            // Not being able to remember the choices is no reason to stop the user from working.
            System.err.println("Could not save settings: " + e.getMessage());
        }
    }

    /** The window sizes that fit on this screen; 1280 x 720 is always offered as the minimum. */
    public static List<int[]> windowSizesThatFit() {
        DisplayMode screen = GraphicsEnvironment.getLocalGraphicsEnvironment()
                .getDefaultScreenDevice().getDisplayMode();
        List<int[]> fitting = new ArrayList<>();
        for (int[] size : WINDOW_SIZES) {
            if (fitting.isEmpty() || (size[0] <= screen.getWidth() && size[1] <= screen.getHeight())) {
                fitting.add(size);
            }
        }
        return fitting;
    }

    /** Scenes opened or saved most recently, newest first; files that no longer exist are left out. */
    public static List<File> recentScenes() {
        Preferences store = Preferences.userRoot().node(RECENT_KEY);
        List<File> scenes = new ArrayList<>();
        for (int i = 0; i < MAX_RECENT; i++) {
            String path = store.get(String.valueOf(i), null);
            // Only current scene packages; files of other kinds are skipped.
            if (path != null && path.endsWith(SceneFile.EXTENSION) && new File(path).isFile()) {
                scenes.add(new File(path));
            }
        }
        return scenes;
    }

    /** Puts {@code scene} at the top of the recent scenes. */
    public static void rememberScene(File scene) {
        List<File> scenes = recentScenes();
        scenes.removeIf(each -> each.getAbsoluteFile().equals(scene.getAbsoluteFile()));
        scenes.add(0, scene.getAbsoluteFile());
        // Kept apart from the window settings, which the engine rewrites as a whole when it saves them.
        Preferences store = Preferences.userRoot().node(RECENT_KEY);
        try {
            store.clear();
            for (int i = 0; i < Math.min(MAX_RECENT, scenes.size()); i++) {
                store.put(String.valueOf(i), scenes.get(i).getPath());
            }
            store.flush();
        } catch (BackingStoreException e) {
            System.err.println("Could not remember recent scenes: " + e.getMessage());
        }
    }
}
