package com.kitastudio.scene;

import com.jme3.asset.AssetManager;
import com.jme3.bounding.BoundingBox;
import com.jme3.bounding.BoundingVolume;
import com.jme3.collision.CollisionResults;
import com.jme3.math.ColorRGBA;
import com.jme3.math.FastMath;
import com.jme3.math.Quaternion;
import com.jme3.math.Vector3f;
import com.jme3.math.Ray;
import com.jme3.renderer.queue.RenderQueue.ShadowMode;
import com.jme3.scene.Node;
import com.jme3.scene.Spatial;
import com.jme3.texture.Image;
import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** Every object in the shot; each shape is scaled to 1 metre first, so a prop's size in metres is its scale. */
public class Props {

    public static final float DEFAULT_SIZE = 1.8f;
    // Words are wide, so text starts a little smaller than models.
    public static final float DEFAULT_TEXT_SIZE = 1.4f;
    /** Do not change it. */
    public static final ColorRGBA DEFAULT_TEXT_COLOUR = new ColorRGBA(0.95f, 0.95f, 0.95f, 1f);
    private static final int NAME_LENGTH = 18;
    public static final float MIN_SIZE = 0.1f;
    public static final float MAX_SIZE = 4f;
    public static final float MAX_OFFSET = 5f;
    public static final float MAX_HEIGHT = 5f;
    // So new props do not appear inside each other.
    private static final float SPACING = 1.6f;

    private final AssetManager assetManager;
    private final Node scene;
    private final List<Prop> props = new ArrayList<>();
    // One read-only view, so code checking the props every frame makes no new objects.
    private final List<Prop> readOnly = Collections.unmodifiableList(props);
    private final Quaternion rotation = new Quaternion();
    private final CollisionResults hits = new CollisionResults();
    private float pickDistance;

    public Props(AssetManager assetManager, Node scene) {
        this.assetManager = assetManager;
        this.scene = scene;
    }

    public Prop add(BuiltInModel model) {
        return place(Prop.Kind.MODEL, model.getDisplayName(), assetManager.loadModel(model.getAssetPath()),
                model, null, DEFAULT_SIZE);
    }

    public Prop importFile(File file) throws IOException {
        Spatial model = ModelFiles.load(assetManager, file);
        if (largestSide(measure(model)) <= 0f) {
            throw new IOException(file.getName() + " has nothing to show");
        }
        return place(Prop.Kind.MODEL, nameWithoutExtension(file), model, null, file, DEFAULT_SIZE);
    }

    public Prop addText(String text, ColorRGBA colour) {
        String words = text.isBlank() ? "Text" : text;
        Prop prop = place(Prop.Kind.TEXT, textName(words), TextShape.build(assetManager, words, colour),
                null, null, DEFAULT_TEXT_SIZE);
        prop.setText(words);
        // Point the letters at the prop's own copy of the colour, not the caller's.
        setColour(prop, colour);
        return prop;
    }

    public Prop addCutout(File file, Image picture) {
        return place(Prop.Kind.CUTOUT, nameWithoutExtension(file), CutoutShape.build(assetManager, picture),
                null, file, DEFAULT_SIZE);
    }

    /** Blank text is ignored. */
    public void setText(Prop prop, String text) {
        if (prop.getKind() != Prop.Kind.TEXT || text.isBlank() || text.equals(prop.getText())) {
            return;
        }
        Node letters = TextShape.build(assetManager, text, prop.getColour());
        fitToOneMetre(letters);
        setFootprint(prop, letters);
        letters.setShadowMode(ShadowMode.CastAndReceive);
        prop.holder.detachAllChildren();
        prop.holder.attachChild(letters);
        prop.setText(text);
        prop.setName(textName(text));
    }

    public void setColour(Prop prop, ColorRGBA colour) {
        if (prop.getKind() == Prop.Kind.TEXT) {
            // The letters' materials share the prop's colour object, so they change with it.
            prop.setColour(colour);
            TextShape.setColour((Node) prop.holder.getChild(0), prop.getColour());
        }
    }

    public void remove(Prop prop) {
        prop.holder.removeFromParent();
        props.remove(prop);
    }

    public void clear() {
        for (Prop prop : new ArrayList<>(props)) {
            remove(prop);
        }
    }

    /** In list order: the order added, unless the user rearranged them. */
    public List<Prop> getAll() {
        return readOnly;
    }

    public void move(Prop prop, int steps) {
        int from = props.indexOf(prop);
        int to = Math.max(0, Math.min(props.size() - 1, from + steps));
        if (from >= 0 && to != from) {
            props.remove(from);
            props.add(to, prop);
        }
    }

    public Prop pick(Ray ray) {
        Prop nearest = null;
        pickDistance = Float.MAX_VALUE;
        for (Prop prop : props) {
            // Locked objects let the click through to whatever is behind them.
            if (prop.isLocked()) {
                continue;
            }
            hits.clear();
            prop.holder.collideWith(ray, hits);
            if (hits.size() > 0 && hits.getClosestCollision().getDistance() < pickDistance) {
                pickDistance = hits.getClosestCollision().getDistance();
                nearest = prop;
            }
        }
        return nearest;
    }

    public void setLocked(Prop prop, boolean locked) {
        prop.setLocked(locked);
    }

    /** Distance of the last {@link #pick}, so it can be compared with lights. */
    public float getPickDistance() {
        return pickDistance;
    }

    public Vector3f centreOf(Prop prop, Vector3f store) {
        return store.set(prop.holder.getWorldBound().getCenter());
    }

    /** Where {@code ray} meets the level plane at {@code height}; false when it never reaches it. */
    public boolean pointAtHeight(Ray ray, float height, Vector3f store) {
        Vector3f origin = ray.getOrigin();
        Vector3f direction = ray.getDirection();
        if (FastMath.abs(direction.y) < 0.001f) {
            return false;
        }
        float distance = (height - origin.y) / direction.y;
        if (distance <= 0f) {
            return false;
        }
        store.set(direction).multLocal(distance).addLocal(origin);
        return true;
    }

    /** {@code x}/{@code z} are metres from the set's centre, {@code size} the largest side in metres. */
    public void setPlacement(Prop prop, float x, float y, float z, float turn, float size) {
        prop.setPlacement(
                FastMath.clamp(x, -MAX_OFFSET, MAX_OFFSET),
                FastMath.clamp(y, 0f, MAX_HEIGHT),
                FastMath.clamp(z, -MAX_OFFSET, MAX_OFFSET),
                turn,
                FastMath.clamp(size, MIN_SIZE, MAX_SIZE));
        prop.holder.setLocalTranslation(prop.getX(), prop.getY(), prop.getZ());
        prop.holder.setLocalRotation(
                rotation.fromAngleNormalAxis(prop.getTurn() * FastMath.DEG_TO_RAD, Vector3f.UNIT_Y));
        prop.holder.setLocalScale(prop.getSize());
    }

    private Prop place(Prop.Kind kind, String baseName, Spatial model, BuiltInModel builtIn, File file,
                       float size) {
        fitToOneMetre(model);
        model.setShadowMode(ShadowMode.CastAndReceive);
        Node holder = new Node(baseName);
        Prop prop = new Prop(kind, uniqueName(baseName), holder, builtIn, file);
        // Before attaching: measuring reads the shape's world bound, which is its own only while it has no parent.
        setFootprint(prop, model);
        holder.attachChild(model);
        scene.attachChild(holder);
        props.add(prop);
        setPlacement(prop, nextFreeX(), 0, 0, 0, size);
        return prop;
    }

    private static String textName(String text) {
        String line = text.strip().replaceAll("\\s+", " ");
        return line.length() > NAME_LENGTH ? line.substring(0, NAME_LENGTH - 1) + "\u2026" : line;
    }

    private static void fitToOneMetre(Spatial model) {
        float largestSide = largestSide(measure(model));
        if (largestSide <= 0f) {
            return;
        }
        model.setLocalScale(model.getLocalScale().divide(largestSide));

        BoundingBox box = measure(model);
        Vector3f centre = box.getCenter();
        float bottom = centre.y - box.getYExtent();
        model.move(-centre.x, -bottom, -centre.z);
    }

    // Measured once the shape is 1 m, so the footprint scales with the prop's size.
    private static void setFootprint(Prop prop, Spatial shape) {
        BoundingBox box = measure(shape);
        prop.setFootprint(2f * box.getXExtent(), 2f * box.getZExtent());
    }

    private static float largestSide(BoundingBox box) {
        return 2f * Math.max(box.getXExtent(), Math.max(box.getYExtent(), box.getZExtent()));
    }

    private static BoundingBox measure(Spatial model) {
        model.updateGeometricState();
        BoundingVolume bound = model.getWorldBound();
        if (bound instanceof BoundingBox box) {
            return box;
        }
        // Some models report a sphere (or nothing) instead; turn it into a box.
        BoundingBox box = new BoundingBox();
        if (bound != null) {
            box.mergeLocal(bound);
        }
        return box;
    }

    private float nextFreeX() {
        int index = props.size() - 1;
        if (index == 0) {
            return 0;
        }
        int step = (index + 1) / 2;
        float side = index % 2 == 1 ? 1 : -1;
        return FastMath.clamp(side * step * SPACING, -MAX_OFFSET, MAX_OFFSET);
    }

    private String uniqueName(String baseName) {
        int copies = 0;
        for (Prop prop : props) {
            if (prop.getName().equals(baseName) || prop.getName().matches(java.util.regex.Pattern.quote(baseName)
                    + " \\d+")) {
                copies++;
            }
        }
        return copies == 0 ? baseName : baseName + " " + (copies + 1);
    }

    private static String nameWithoutExtension(File file) {
        String name = file.getName();
        int dot = name.lastIndexOf('.');
        return dot > 0 ? name.substring(0, dot) : name;
    }
}
