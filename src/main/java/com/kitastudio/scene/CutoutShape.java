package com.kitastudio.scene;

import com.jme3.asset.AssetManager;
import com.jme3.material.Material;
import com.jme3.math.ColorRGBA;
import com.jme3.scene.Geometry;
import com.jme3.scene.Node;
import com.jme3.texture.Image;
import com.jme3.texture.Texture2D;

/** A picture standing as a thin card, see-through parts cut away, so it casts a shaped shadow. */
final class CutoutShape {

    // The card's thickness, as a share of its height.
    private static final float THICKNESS = 0.01f;

    private CutoutShape() {
    }

    /** The cutout, one unit high and as wide as the picture's shape, standing on its bottom edge. */
    static Node build(AssetManager assetManager, Image picture) {
        float width = (float) picture.getWidth() / picture.getHeight();
        float half = THICKNESS / 2f;
        Material material = FlatFaces.pictureMaterial(assetManager, new Texture2D(picture), ColorRGBA.White);
        Geometry front = FlatFaces.face("Cutout front", -width / 2f, 0, width / 2f, 1, half, true);
        Geometry back = FlatFaces.face("Cutout back", -width / 2f, 0, width / 2f, 1, -half, false);
        front.setMaterial(material);
        back.setMaterial(material);
        Node card = new Node("Cutout");
        card.attachChild(front);
        card.attachChild(back);
        return card;
    }
}
