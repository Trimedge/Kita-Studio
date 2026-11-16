package com.kitastudio.scene;

import com.jme3.asset.AssetManager;
import com.jme3.asset.plugins.FileLocator;
import com.jme3.bounding.BoundingBox;
import com.jme3.bounding.BoundingVolume;
import com.jme3.collision.CollisionResults;
import com.jme3.math.FastMath;
import com.jme3.math.Quaternion;
import com.jme3.math.Vector3f;
import com.jme3.math.Ray;
import com.jme3.renderer.queue.RenderQueue.ShadowMode;
import com.jme3.scene.Node;
import com.jme3.scene.Spatial;
import java.io.File;
import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Every object standing in the shot. Any number can be added, from the built-in set or from files.
 *
 * Models arrive in every size: one artist works in metres, another in centimetres. So each model is
 * first shrunk or grown to exactly 1 metre and stood on the floor; after that, a prop's size in metres
 * is simply its scale.
 */
public class Props {

    public static final float DEFAULT_SIZE = 1.8f;
    public static final float MIN_SIZE = 0.1f;
    public static final float MAX_SIZE = 4f;
    public static final float MAX_OFFSET = 5f;
    // New props are placed side by side this far apart, so they do not appear inside each other.
    private static final float SPACING = 1.6f;

    private final AssetManager assetManager;
    private final Node scene;
    private final List<Prop> props = new ArrayList<>();
    // Disk roots ("/" on Linux and macOS, "C:\" and so on on Windows) the asset manager may read from.
    private final Set<Path> registeredRoots = new HashSet<>();
    // Reused when a prop turns, so dragging the slider creates no new objects.
    private final Quaternion rotation = new Quaternion();
    // Reused by pick(), which runs on every click in the 3D view.
    private final CollisionResults hits = new CollisionResults();

    public Props(AssetManager assetManager, Node scene) {
        this.assetManager = assetManager;
        this.scene = scene;
    }

    /** Adds a model from the built-in set. Files in src/main/resources are on the classpath. */
    public Prop add(BuiltInModel model) {
        return place(model.getDisplayName(), assetManager.loadModel(model.getAssetPath()), model, null);
    }

    /**
     * Adds a model from the user's disk: glTF (.gltf, .glb) or OBJ (.obj).
     * Textures next to the file are found too, because the loader looks them up relative to it.
     */
    public Prop importFile(File file) throws IOException {
        Path path = file.toPath().toAbsolutePath();
        Path root = path.getRoot();
        // Let the asset manager read anywhere on this disk. The asset's name is then its full path,
        // so two different files that are both called "model.glb" never get mixed up.
        if (registeredRoots.add(root)) {
            assetManager.registerLocator(root.toString(), FileLocator.class);
        }
        String assetName = root.relativize(path).toString().replace(File.separatorChar, '/');

        Spatial model;
        try {
            model = assetManager.loadModel(assetName);
        } catch (RuntimeException e) {
            // A file from the user's disk can be broken in many ways, and each loader fails differently;
            // whatever the reason, report it instead of crashing the studio. The engine logs the details.
            throw new IOException("Could not read " + file.getName() + " as a 3D model", e);
        }
        if (largestSide(measure(model)) <= 0f) {
            throw new IOException(file.getName() + " has nothing to show");
        }
        return place(nameWithoutExtension(file), model, null, file);
    }

    /** Takes one prop out of the shot. */
    public void remove(Prop prop) {
        prop.holder.removeFromParent();
        props.remove(prop);
    }

    /** Takes every prop out of the shot, for example before opening a saved scene. */
    public void clear() {
        for (Prop prop : new ArrayList<>(props)) {
            remove(prop);
        }
    }

    /** The props in the shot, in list order: the order they were added, unless the user rearranged them. */
    public List<Prop> getAll() {
        return Collections.unmodifiableList(props);
    }

    /** Moves a prop up (negative {@code steps}) or down the list, stopping at either end. */
    public void move(Prop prop, int steps) {
        int from = props.indexOf(prop);
        int to = Math.max(0, Math.min(props.size() - 1, from + steps));
        if (from >= 0 && to != from) {
            props.remove(from);
            props.add(to, prop);
        }
    }

    /** The prop nearest the camera along {@code ray} (a line from the camera through the mouse), or null. */
    public Prop pick(Ray ray) {
        Prop nearest = null;
        float nearestDistance = Float.MAX_VALUE;
        for (Prop prop : props) {
            hits.clear();
            prop.holder.collideWith(ray, hits);
            if (hits.size() > 0 && hits.getClosestCollision().getDistance() < nearestDistance) {
                nearestDistance = hits.getClosestCollision().getDistance();
                nearest = prop;
            }
        }
        return nearest;
    }

    /**
     * Where {@code ray} meets the floor, written into {@code store}. Returns false when the ray points
     * at or above the horizon and never reaches the floor.
     */
    public boolean pointOnFloor(Ray ray, Vector3f store) {
        Vector3f origin = ray.getOrigin();
        Vector3f direction = ray.getDirection();
        // The floor is the flat plane at height 0; a ray only reaches it while it points downwards.
        if (direction.y > -0.001f) {
            return false;
        }
        float distance = -origin.y / direction.y;
        store.set(direction).multLocal(distance).addLocal(origin);
        return true;
    }

    /**
     * Moves, turns and sizes a prop. {@code x} and {@code z} are metres from the set's centre,
     * {@code turn} is degrees, {@code size} is its largest side in metres.
     */
    public void setPlacement(Prop prop, float x, float z, float turn, float size) {
        prop.setPlacement(
                FastMath.clamp(x, -MAX_OFFSET, MAX_OFFSET),
                FastMath.clamp(z, -MAX_OFFSET, MAX_OFFSET),
                turn,
                FastMath.clamp(size, MIN_SIZE, MAX_SIZE));
        prop.holder.setLocalTranslation(prop.getX(), 0, prop.getZ());
        prop.holder.setLocalRotation(
                rotation.fromAngleNormalAxis(prop.getTurn() * FastMath.DEG_TO_RAD, Vector3f.UNIT_Y));
        prop.holder.setLocalScale(prop.getSize());
    }

    private Prop place(String baseName, Spatial model, BuiltInModel builtIn, File file) {
        fitToOneMetre(model);
        // The prop throws a shadow on the floor and on other props, and receives theirs.
        model.setShadowMode(ShadowMode.CastAndReceive);
        Node holder = new Node(baseName);
        holder.attachChild(model);
        scene.attachChild(holder);

        Prop prop = new Prop(uniqueName(baseName), holder, builtIn, file);
        props.add(prop);
        setPlacement(prop, nextFreeX(), 0, 0, DEFAULT_SIZE);
        return prop;
    }

    // Scales the model so its largest side is 1, then moves it so it is centred and its lowest point
    // touches the floor.
    private static void fitToOneMetre(Spatial model) {
        float largestSide = largestSide(measure(model));
        if (largestSide <= 0f) {
            // A model with no size at all: there is nothing sensible to scale.
            return;
        }
        model.setLocalScale(model.getLocalScale().divide(largestSide));

        BoundingBox box = measure(model);
        Vector3f centre = box.getCenter();
        float bottom = centre.y - box.getYExtent();
        model.move(-centre.x, -bottom, -centre.z);
    }

    private static float largestSide(BoundingBox box) {
        return 2f * Math.max(box.getXExtent(), Math.max(box.getYExtent(), box.getZExtent()));
    }

    // The bounding box is the smallest box around the whole model, in world units.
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

    // The first prop stands in the centre; the next ones go right, left, further right, further left...
    private float nextFreeX() {
        int index = props.size() - 1;
        if (index == 0) {
            return 0;
        }
        int step = (index + 1) / 2;
        float side = index % 2 == 1 ? 1 : -1;
        return FastMath.clamp(side * step * SPACING, -MAX_OFFSET, MAX_OFFSET);
    }

    // "Apple", then "Apple 2", "Apple 3"... so the list never shows two identical names.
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
