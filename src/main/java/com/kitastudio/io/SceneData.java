package com.kitastudio.io;

import java.util.ArrayList;
import java.util.List;

/**
 * Everything a saved scene remembers, as plain values: no engine objects, so it can be written to and
 * read from a JSON file without touching the 3D scene. The interface fills one in from the studio before
 * saving, and sets the studio up from one after opening.
 */
public class SceneData {

    /** One object: either a built-in model (its name, such as "MARBLE_BUST") or a file path. */
    public static class Item {
        public String builtIn;
        public String file;
        public float x;
        public float z;
        public float turn;
        public float size;
    }

    /** One light, in photography terms. */
    public static class LightItem {
        public String equipment;
        public boolean shadows;
        public float angle;
        public float height;
        public float distance;
        public float stops;
        public float kelvin;
        public float size;
    }

    /** One effect layer: an effect or a colour filter (the other name is empty), bottom layer first. */
    public static class LayerItem {
        public String effect;
        public String colourFilter;
        public boolean visible;
        public float strength;
        /** The filter's colour (red, green, blue); only used for a CUSTOM colour filter. */
        public float[] colour = {1, 1, 1};
    }

    // Camera
    public float[] position = {0, 2, 9};
    public float[] rotation = {0, 0, 0, 1};
    public float focalLength = 50;
    public boolean locked;
    public float exposure;
    public float whiteBalance = 5500;
    public String aspect = "FREE";
    public boolean thirds;

    // Stage: a premade backdrop name, or a picture file, or neither.
    public String premadeBackdrop;
    public String backdropFile;
    public boolean floor = true;

    public final List<Item> objects = new ArrayList<>();
    public final List<LightItem> lights = new ArrayList<>();
    public final List<LayerItem> layers = new ArrayList<>();
}
