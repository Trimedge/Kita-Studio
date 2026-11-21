package com.kitastudio.io;

import com.jme3.system.AppSettings;
import java.awt.DisplayMode;
import java.awt.GraphicsEnvironment;
import java.io.File;
import java.util.ArrayList;
import java.util.List;
import java.util.prefs.BackingStoreException;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.prefs.Preferences;

/** Saves and loads the studio settings in Java Preferences; shared by the launcher and the Settings dock. */
public final class SettingsStore {

    private static final Logger LOG = Logger.getLogger(SettingsStore.class.getName());
    /** The docks and a usable 3D view need at least 1280 x 720. */
    public static final int[][] WINDOW_SIZES = {{1280, 720}, {1600, 900}, {1920, 1080}, {2560, 1440}};

    private static final String PREFERENCES_KEY = "KitaStudio";
    private static final String RECENT_KEY = "KitaStudioRecent";
    private static final int MAX_RECENT = 6;

    private SettingsStore() {
    }

    public static AppSettings load() {
        AppSettings settings = new AppSettings(true);
        settings.setResolution(1280, 720);
        settings.setVSync(true);
        try {
            settings.load(PREFERENCES_KEY);
        } catch (BackingStoreException e) {
            LOG.log(Level.WARNING, "Could not read settings", e);
        }
        settings.setTitle("Kita Studio");
        settings.setIcons(com.kitastudio.ui.Logo.windowIcons());
        settings.setResizable(true);
        // XWayland on Wayland: more reliable keyboard focus and mouse-look.
        settings.setX11PlatformPreferred(true);
        // The studio plays no sound, and the Flatpak has no audio device: the engine must not open one.
        settings.setAudioRenderer(null);
        return settings;
    }

    public static void save(AppSettings settings) {
        try {
            settings.save(PREFERENCES_KEY);
        } catch (BackingStoreException e) {
            LOG.log(Level.WARNING, "Could not save settings", e);
        }
    }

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

    public static List<File> recentScenes() {
        Preferences store = Preferences.userRoot().node(RECENT_KEY);
        List<File> scenes = new ArrayList<>();
        for (int i = 0; i < MAX_RECENT; i++) {
            String path = store.get(String.valueOf(i), null);
            if (path != null && path.endsWith(SceneFile.EXTENSION) && new File(path).isFile()) {
                scenes.add(new File(path));
            }
        }
        return scenes;
    }

    public static void rememberScene(File scene) {
        List<File> scenes = recentScenes();
        scenes.removeIf(each -> each.getAbsoluteFile().equals(scene.getAbsoluteFile()));
        scenes.add(0, scene.getAbsoluteFile());
        // Kept apart: the engine rewrites the window settings node as a whole.
        Preferences store = Preferences.userRoot().node(RECENT_KEY);
        try {
            store.clear();
            for (int i = 0; i < Math.min(MAX_RECENT, scenes.size()); i++) {
                store.put(String.valueOf(i), scenes.get(i).getPath());
            }
            store.flush();
        } catch (BackingStoreException e) {
            LOG.log(Level.WARNING, "Could not remember recent scenes", e);
        }
    }
}
