package com.kitastudio.scene;

import com.jme3.math.ColorRGBA;
import com.jme3.scene.Node;
import java.io.File;

/** One object in the shot; read-only here, changed through {@link Props}. Place is in metres and degrees. */
public class Prop {

    public enum Kind {
        MODEL,
        TEXT,
        CUTOUT
    }

    private final Kind kind;
    private String name;
    // Kept so a saved scene can make it again.
    private final BuiltInModel builtIn;
    private final File file;
    private String text;
    private final ColorRGBA colour = new ColorRGBA(ColorRGBA.White);
    private float x;
    private float y;
    private float z;
    private float turn;
    private float size;
    // Of the shape at 1 m, before turning; the footprint grows with size.
    private float unitWidth;
    private float unitDepth;
    private boolean locked;

    // The shape inside is already scaled to 1 metre and stood on the floor, so the holder alone sets placement.
    final Node holder;

    Prop(Kind kind, String name, Node holder, BuiltInModel builtIn, File file) {
        this.kind = kind;
        this.name = name;
        this.holder = holder;
        this.builtIn = builtIn;
        this.file = file;
    }

    public Kind getKind() {
        return kind;
    }

    public String getName() {
        return name;
    }

    public BuiltInModel getBuiltIn() {
        return builtIn;
    }

    public File getFile() {
        return file;
    }

    public String getText() {
        return text;
    }

    /** Do not change it; use {@link Props#setColour}. */
    public ColorRGBA getColour() {
        return colour;
    }

    /** Metres right of the set's centre, as seen from the starting camera. */
    public float getX() {
        return x;
    }

    public float getY() {
        return y;
    }

    /** Metres towards the camera from the set's centre. */
    public float getZ() {
        return z;
    }

    public float getTurn() {
        return turn;
    }

    public float getSize() {
        return size;
    }

    /** Metres side to side from above, before turning, at the current size. */
    public float getFootprintWidth() {
        return unitWidth * size;
    }

    /** Metres front to back from above, before turning, at the current size. */
    public float getFootprintDepth() {
        return unitDepth * size;
    }

    public boolean isLocked() {
        return locked;
    }

    void setLocked(boolean locked) {
        this.locked = locked;
    }

    void setName(String name) {
        this.name = name;
    }

    void setText(String text) {
        this.text = text;
    }

    void setColour(ColorRGBA colour) {
        this.colour.set(colour.r, colour.g, colour.b, 1f);
    }

    void setFootprint(float width, float depth) {
        this.unitWidth = width;
        this.unitDepth = depth;
    }

    void setPlacement(float x, float y, float z, float turn, float size) {
        this.x = x;
        this.y = y;
        this.z = z;
        this.turn = turn;
        this.size = size;
    }
}
