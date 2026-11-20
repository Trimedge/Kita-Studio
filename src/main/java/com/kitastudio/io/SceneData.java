package com.kitastudio.io;

import java.util.ArrayList;
import java.util.List;

/** Everything a saved scene remembers, as plain values with no engine objects. */
public class SceneData {

    /** {@code kind} is "MODEL", "TEXT" or "CUTOUT". */
    public static class Item {
        public String kind = "MODEL";
        public String builtIn;
        public String file;
        public String text;
        public float[] colour = {1, 1, 1};
        public float x;
        // Missing (0) in older scenes.
        public float y;
        public float z;
        public float turn;
        public float size;
        /** Missing (false) in older scenes. */
        public boolean locked;
    }

    public static class LightItem {
        public String equipment;
        public boolean shadows;
        public float angle;
        public float height;
        public float distance;
        public float stops;
        public float kelvin;
        public float size;
        public String surface;
        /** Missing (false) in older scenes. */
        public boolean locked;
    }

    public static class LayerItem {
        public String effect;
        public String colourFilter;
        /** Path of the .cube file for a LUT layer, else null; empty when a scene file's LUT was unusable. */
        public String lut;
        public boolean visible;
        public float strength;
        /** Only used for a CUSTOM colour filter. */
        public float[] colour = {1, 1, 1};
        /** In the order and units of Effect.getSettings(); may be shorter. */
        public float[] settings = {};

        public LayerItem copy() {
            LayerItem copy = new LayerItem();
            copy.effect = effect;
            copy.colourFilter = colourFilter;
            copy.lut = lut;
            copy.visible = visible;
            copy.strength = strength;
            copy.colour = colour.clone();
            copy.settings = settings.clone();
            return copy;
        }
    }

    public static class ViewItem {
        public String name;
        public float[] position = {0, 2, 9};
        public float[] rotation = {0, 0, 0, 1};
        public float focalLength = 50;
        public String aspect = "FREE";
        public float aspectWidth;
        public float aspectHeight;
        /** The view's own lights; null: it uses the scene's shared lights (and in older scenes). */
        public List<LightItem> lights;
    }

    /** A comment on the Comments tab; {@code written} is local time such as "2026-11-19T14:05". */
    public static class CommentItem {
        /** Which account wrote it ("local:<random ID>"); missing (null) in comments saved before there were IDs. */
        public String authorId;
        public String author;
        /** Missing (null) in comments written before accounts had one. */
        public String email;
        public String written;
        public String text;
    }

    public float[] position = {0, 2, 9};
    public float[] rotation = {0, 0, 0, 1};
    public float focalLength = 50;
    public float aperture = 8;
    public float focusDistance = 9;
    public boolean locked;
    public float exposure;
    public float whiteBalance = 5500;
    public float contrast;
    public float highlights;
    public float shadows;
    public float whites;
    public float blacks;
    public String aspect = "FREE";
    // Only read back when aspect is "CUSTOM" (presets are found by name).
    public float aspectWidth;
    public float aspectHeight;
    public String guide = "NONE";
    public int guideTurn;

    public String premadeBackdrop;
    public String backdropFile;
    public boolean floor = true;
    public String setKind = "NONE";
    public String setName;
    public float[] setColour = {0.92f, 0.92f, 0.92f};
    public String setFile;
    public float setX;
    public float setZ;
    public float setTurn;
    public float setScale = 1f;

    // Notes tab; missing (null) in older scenes.
    public String title;
    public String photographer;
    public String copyright;
    public String description;
    public final List<CommentItem> comments = new ArrayList<>();

    public final List<Item> objects = new ArrayList<>();
    public final List<LightItem> lights = new ArrayList<>();
    public final List<LayerItem> layers = new ArrayList<>();
    public final List<ViewItem> views = new ArrayList<>();
}
