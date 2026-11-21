package com.kitastudio.io;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/** A content pack as read from its pack.json: models, backdrops, 3D sets, lighting setups and looks, and no code. */
public class PackData {

    /** A file in the pack; {@code file} is an absolute path once the pack is read from its folder. */
    public static class Item {
        public String name;
        public String file;
    }

    public static class Setup {
        public String name;
        public String description;
        public final List<SceneData.LightItem> lights = new ArrayList<>();
    }

    public String name;
    public String author;
    public String description;
    /** The pack's own folder in the packs folder. */
    public Path folder;
    public final List<Item> models = new ArrayList<>();
    public final List<Item> backdrops = new ArrayList<>();
    public final List<Item> sets = new ArrayList<>();
    public final List<Setup> setups = new ArrayList<>();
    /** LUT paths point into the pack folder. */
    public final List<LookData> looks = new ArrayList<>();
    // The .kitalook files as written in pack.json, before PackLibrary reads them into looks.
    final List<String> lookFiles = new ArrayList<>();

    public boolean isEmpty() {
        return models.isEmpty() && backdrops.isEmpty() && sets.isEmpty() && setups.isEmpty() && looks.isEmpty();
    }
}
