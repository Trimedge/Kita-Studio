package com.kitastudio.scene;

import com.jme3.math.ColorRGBA;
import com.jme3.scene.Node;
import java.io.File;

/**
 * One object standing in the shot: a 3D model (built-in or imported), 3D text, or a picture cutout.
 * Other parts only read it; changes go through {@link Props}, which keeps the 3D object in step.
 *
 * Its place is stored in studio terms: metres left/right and front/back of the set's centre,
 * degrees turned, and its size as the length of its largest side in metres.
 */
public class Prop {

    /** What sort of object a prop is. */
    public enum Kind {
        /** A 3D model: built in, or imported from a glTF, GLB or OBJ file. */
        MODEL,
        /** Letters with depth, like a sign. */
        TEXT,
        /** A picture standing as a thin card, its see-through parts cut away. */
        CUTOUT
    }

    private final Kind kind;
    private String name;
    // Where it came from, so a saved scene can make it again: a built-in model, or a model or picture file.
    private final BuiltInModel builtIn;
    private final File file;
    // Text props only: the words and their colour.
    private String text;
    private final ColorRGBA colour = new ColorRGBA(ColorRGBA.White);
    private float x;
    private float z;
    private float turn;
    private float size;

    // The engine object stays inside the scene package. The shape hangs inside this holder,
    // already scaled to 1 metre and stood on the floor, so the holder alone sets place, turn and size.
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

    /** The built-in model this is, or null. */
    public BuiltInModel getBuiltIn() {
        return builtIn;
    }

    /** The model or picture file it was made from, or null for built-in models and text. */
    public File getFile() {
        return file;
    }

    /** The words of a text prop, or null for other kinds. */
    public String getText() {
        return text;
    }

    /** The colour of a text prop's letters. Do not change it; use {@link Props#setColour}. */
    public ColorRGBA getColour() {
        return colour;
    }

    /** Metres to the right of the set's centre (negative is left), as seen from the starting camera. */
    public float getX() {
        return x;
    }

    /** Metres towards the camera from the set's centre (negative is further back). */
    public float getZ() {
        return z;
    }

    /** Degrees turned around its upright axis. */
    public float getTurn() {
        return turn;
    }

    /** Length of its largest side in metres. */
    public float getSize() {
        return size;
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

    void setPlacement(float x, float z, float turn, float size) {
        this.x = x;
        this.z = z;
        this.turn = turn;
        this.size = size;
    }
}
