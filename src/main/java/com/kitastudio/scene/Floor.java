package com.kitastudio.scene;

import com.jme3.asset.AssetManager;
import com.jme3.material.Material;
import com.jme3.math.ColorRGBA;
import com.jme3.renderer.queue.RenderQueue.ShadowMode;
import com.jme3.scene.Geometry;
import com.jme3.scene.Node;
import com.jme3.scene.shape.Box;

/** The shadow-catching studio floor; a 3D set may cover it without changing whether the user wants it. */
public class Floor {

    private final Node scene;
    private final Geometry floor;
    private boolean wanted = true;
    private boolean covered;

    public Floor(AssetManager assetManager, Node scene) {
        this.scene = scene;
        // A very flat box works as a floor; its top surface sits at height 0.
        floor = new Geometry("Floor", new Box(10, 0.05f, 10));
        floor.setLocalTranslation(0, -0.05f, 0);
        Material material = new Material(assetManager, "Common/MatDefs/Light/Lighting.j3md");
        material.setBoolean("UseMaterialColors", true);
        material.setColor("Diffuse", ColorRGBA.LightGray);
        floor.setMaterial(material);
        // The floor only needs to show shadows, not cast them.
        floor.setShadowMode(ShadowMode.Receive);
        scene.attachChild(floor);
    }

    /** Whether the user wants the floor shown (even if a 3D set covers it right now). */
    public boolean isVisible() {
        return wanted;
    }

    public void setVisible(boolean visible) {
        wanted = visible;
        update();
    }

    // Called by StageSet while a set with its own floor is up.
    void setCovered(boolean covered) {
        this.covered = covered;
        update();
    }

    private void update() {
        boolean shown = wanted && !covered;
        if (shown && floor.getParent() == null) {
            scene.attachChild(floor);
        } else if (!shown) {
            floor.removeFromParent();
        }
    }
}
