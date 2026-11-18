package com.kitastudio.io;

import java.util.ArrayList;
import java.util.List;

/** Everything a saved scene remembers, as plain values with no engine objects. */
public class SceneData {

    /**
     * One object. {@code kind} is "MODEL" (a built-in model's name, such as "MARBLE_BUST", or a model
     * file), "TEXT" (its words and colour) or "CUTOUT" (a picture file).
     */
    public static class Item {
        public String kind = "MODEL";
        public String builtIn;
        public String file;
        public String text;
        public float[] colour = {1, 1, 1};
        public float x;
        // Metres above the floor; missing (0) in scenes saved before objects could be lifted.
        public float y;
        public float z;
        public float turn;
        public float size;
        /** Locked against clicks and drags in the 3D view; missing (false) in older scenes. */
        public boolean locked;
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
        /** A reflector's surface ("WHITE", "SILVER", "GOLD"); null for lights. */
        public String surface;
        /** Locked against clicks, drags and the light keys in the 3D view; missing (false) in older scenes. */
        public boolean locked;
    }

    /** One effect layer: an effect or a colour filter (the other name is empty), bottom layer first. */
    public static class LayerItem {
        public String effect;
        public String colourFilter;
        public boolean visible;
        public float strength;
        /** The filter's colour (red, green, blue); only used for a CUSTOM colour filter. */
        public float[] colour = {1, 1, 1};
        /** An effect's settings besides strength, in the order and units of Effect.getSettings(); may be shorter. */
        public float[] settings = {};
    }

    /** One saved view: a named camera position, lens and crop shape (the same fields as the camera block). */
    public static class ViewItem {
        public String name;
        public float[] position = {0, 2, 9};
        public float[] rotation = {0, 0, 0, 1};
        public float focalLength = 50;
        public String aspect = "FREE";
        public float aspectWidth;
        public float aspectHeight;
    }

    // Camera
    public float[] position = {0, 2, 9};
    public float[] rotation = {0, 0, 0, 1};
    public float focalLength = 50;
    // f-number, and focus distance in metres.
    public float aperture = 8;
    public float focusDistance = 9;
    public boolean locked;
    public float exposure;
    public float whiteBalance = 5500;
    // The tone sliders, each from -100 to +100.
    public float contrast;
    public float highlights;
    public float shadows;
    public float whites;
    public float blacks;
    // A preset's name ("WIDE"), or "CUSTOM".
    public String aspect = "FREE";
    // The crop's width and height; only read back when aspect is "CUSTOM" (presets are found by name).
    public float aspectWidth;
    public float aspectHeight;
    // A composition guide's name ("THIRDS", "GOLDEN_SPIRAL"…) or "NONE", and which corner it is turned to (0 to 3).
    public String guide = "NONE";
    public int guideTurn;

    // Stage: a premade backdrop name, or a picture file, or neither.
    public String premadeBackdrop;
    public String backdropFile;
    public boolean floor = true;
    // The 3D set: "NONE", "SWEEP" (in setColour), "BUILT_IN" (setName, such as "TABLETOP") or "FILE" (setFile).
    public String setKind = "NONE";
    public String setName;
    public float[] setColour = {0.92f, 0.92f, 0.92f};
    public String setFile;
    // Where the set stands: metres from the centre, degrees turned, and its scale.
    public float setX;
    public float setZ;
    public float setTurn;
    public float setScale = 1f;

    public final List<Item> objects = new ArrayList<>();
    public final List<LightItem> lights = new ArrayList<>();
    public final List<LayerItem> layers = new ArrayList<>();
    public final List<ViewItem> views = new ArrayList<>();
}
