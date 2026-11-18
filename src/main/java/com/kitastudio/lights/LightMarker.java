package com.kitastudio.lights;

import com.jme3.asset.AssetManager;
import com.jme3.material.Material;
import com.jme3.renderer.queue.RenderQueue.ShadowMode;
import com.jme3.scene.Geometry;
import com.jme3.scene.Mesh;
import com.jme3.scene.shape.Box;
import com.jme3.scene.shape.Cylinder;
import com.jme3.scene.shape.Sphere;

/** The small glowing shape that shows and grabs a light in the view; casts no shadow, hidden in exports. */
final class LightMarker {

    private LightMarker() {
    }

    static Geometry create(AssetManager assetManager, Equipment equipment) {
        // Each shape's front (the side facing the subject) points along +Z, which lookAt() aims.
        Mesh shape = switch (equipment) {
            case SOFTBOX -> new Box(0.5f, 0.5f, 0.06f);
            case SPOTLIGHT -> new Cylinder(6, 16, 0.12f, 0.35f, true);
            case BARE_BULB -> new Sphere(12, 16, 0.1f);
            case SUN -> new Sphere(16, 24, 0.35f);
            // A 1 m disc; Lights scales it to the reflector's size.
            case REFLECTOR -> new Cylinder(2, 32, 0.5f, 0.03f, true);
        };
        Geometry marker = new Geometry(equipment.getDisplayName() + " marker", shape);
        // Unshaded: it shows its colour as it is, like a lit lamp, whatever light falls on it.
        marker.setMaterial(new Material(assetManager, "Common/MatDefs/Misc/Unshaded.j3md"));
        // Otherwise the marker would block its own light and throw a shadow of the lamp onto the set.
        marker.setShadowMode(ShadowMode.Off);
        return marker;
    }
}
