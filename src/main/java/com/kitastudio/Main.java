package com.kitastudio;

import com.jme3.app.SimpleApplication;
import com.jme3.light.AmbientLight;
import com.jme3.light.DirectionalLight;
import com.jme3.material.Material;
import com.jme3.math.ColorRGBA;
import com.jme3.math.Vector3f;
import com.jme3.scene.Geometry;
import com.jme3.scene.shape.Box;
import com.simsilica.lemur.GuiGlobals;
import com.simsilica.lemur.Label;

/**
 * Starts Kita Studio. For now it only shows a lit test box and one Lemur label,
 * which proves the engine, lighting and interface are all wired up.
 */
public class Main extends SimpleApplication {

    public static void main(String[] args) {
        // The engine's own settings dialog stays on; it replaces a custom launcher for the assignment.
        new Main().start();
    }

    @Override
    public void simpleInitApp() {
        addTestBox();
        addLights();
        addTitleLabel();
    }

    private void addTestBox() {
        Geometry box = new Geometry("TestBox", new Box(1, 1, 1));
        // Lighting.j3md reacts to lights; Unshaded.j3md would look flat.
        Material material = new Material(assetManager, "Common/MatDefs/Light/Lighting.j3md");
        // Without UseMaterialColors the Diffuse colour below is ignored.
        material.setBoolean("UseMaterialColors", true);
        material.setColor("Diffuse", ColorRGBA.Gray);
        box.setMaterial(material);
        rootNode.attachChild(box);
    }

    private void addLights() {
        DirectionalLight sun = new DirectionalLight();
        sun.setDirection(new Vector3f(-0.5f, -1f, -0.5f).normalizeLocal());
        rootNode.addLight(sun);

        // A little ambient light so the sides facing away from the sun are not pure black.
        AmbientLight ambient = new AmbientLight();
        ambient.setColor(ColorRGBA.White.mult(0.3f));
        rootNode.addLight(ambient);
    }

    private void addTitleLabel() {
        // Lemur must be initialised before any Lemur element is created; it sets up styles and input.
        GuiGlobals.initialize(this);

        Label title = new Label("Kita Studio");
        // guiNode uses pixels with (0, 0) at the bottom-left, and labels hang down from their top-left corner.
        title.setLocalTranslation(10, cam.getHeight() - 10, 0);
        guiNode.attachChild(title);
    }
}