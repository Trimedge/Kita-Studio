package com.kitastudio.scene;

import com.jme3.asset.AssetManager;
import com.jme3.material.Material;
import com.jme3.math.ColorRGBA;
import com.jme3.renderer.queue.RenderQueue.ShadowMode;
import com.jme3.scene.Geometry;
import com.jme3.scene.Node;
import com.jme3.scene.shape.Box;

/**
 * The studio floor: catches the shadows of everything standing on it. It can be hidden, for example
 * when a photo backdrop already shows its own ground.
 */
public class Floor {

    private final Node scene;
    private final Geometry floor;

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

    public boolean isVisible() {
        return floor.getParent() != null;
    }

    public void setVisible(boolean visible) {
        if (visible && floor.getParent() == null) {
            scene.attachChild(floor);
        } else if (!visible) {
            floor.removeFromParent();
        }
    }
}
