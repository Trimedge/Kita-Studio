package com.kitastudio.scene;

import com.jme3.asset.AssetManager;
import com.jme3.bounding.BoundingBox;
import com.jme3.bounding.BoundingVolume;
import com.jme3.math.Vector3f;
import com.jme3.renderer.queue.RenderQueue.ShadowMode;
import com.jme3.scene.Node;
import com.jme3.scene.Spatial;

/**
 * The thing being photographed. Only one subject stands in the studio at a time.
 *
 * Models arrive in every size: one artist works in metres, another in centimetres.
 * So each model is scaled to the same size and stood on the floor in the middle of the set,
 * which is where the lights aim and the camera looks.
 */
public class Subject {

    // The largest side of every subject, in metres: about the size of a person's head and shoulders
    // blown up to fill a portrait frame, and large enough for the standard light distances.
    private static final float SIZE = 1.8f;

    private final AssetManager assetManager;
    private final Node scene;
    private Spatial current;
    private BuiltInModel currentModel;

    public Subject(AssetManager assetManager, Node scene) {
        this.assetManager = assetManager;
        this.scene = scene;
    }

    public BuiltInModel getCurrentModel() {
        return currentModel;
    }

    /** Replaces the current subject with one from the built-in set. */
    public void show(BuiltInModel model) {
        if (current != null) {
            current.removeFromParent();
        }
        current = assetManager.loadModel(model.getAssetPath());
        currentModel = model;
        fitOnFloor(current);
        // The subject throws a shadow on the floor and can also shade itself.
        current.setShadowMode(ShadowMode.CastAndReceive);
        scene.attachChild(current);
    }

    private static void fitOnFloor(Spatial model) {
        BoundingBox box = measure(model);
        float largestSide = 2f * Math.max(box.getXExtent(), Math.max(box.getYExtent(), box.getZExtent()));
        model.setLocalScale(SIZE / largestSide);

        // Measure again at the new size, then move it so it is centred and its lowest point touches the floor.
        box = measure(model);
        Vector3f centre = box.getCenter();
        float bottom = centre.y - box.getYExtent();
        model.move(-centre.x, -bottom, -centre.z);
    }

    // The bounding box is the smallest box around the whole model, in world units.
    private static BoundingBox measure(Spatial model) {
        model.updateGeometricState();
        BoundingVolume bound = model.getWorldBound();
        if (bound instanceof BoundingBox box) {
            return box;
        }
        // Some models report a sphere instead; turn it into a box of the same size.
        BoundingBox box = new BoundingBox();
        box.mergeLocal(bound);
        return box;
    }
}
