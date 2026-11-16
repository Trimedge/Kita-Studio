package com.kitastudio;

import com.jme3.app.SimpleApplication;
import com.jme3.light.AmbientLight;
import com.jme3.light.DirectionalLight;
import com.jme3.material.Material;
import com.jme3.math.ColorRGBA;
import com.jme3.math.Vector3f;
import com.jme3.renderer.queue.RenderQueue.ShadowMode;
import com.jme3.scene.Geometry;
import com.jme3.scene.Spatial;
import com.jme3.scene.shape.Box;
import com.jme3.shadow.DirectionalLightShadowRenderer;
import com.simsilica.lemur.GuiGlobals;
import com.simsilica.lemur.Label;

/**
 * Starts Kita Studio. For now it shows one glTF model standing on a floor,
 * lit by a sun that casts shadows, plus a Lemur label.
 */
public class Main extends SimpleApplication {

    // Shadow map size in pixels: bigger is sharper but slower.
    // Kept in one place so the Low / Medium / High quality setting can change it later.
    private static final int SHADOW_MAP_SIZE = 2048;
    private static final int SHADOW_SPLITS = 3;

    public static void main(String[] args) {
        // The engine's own settings dialog stays on; it replaces a custom launcher for the assignment.
        new Main().start();
    }

    @Override
    public void simpleInitApp() {
        addFloor();
        addModel();
        DirectionalLight sun = addLights();
        addShadows(sun);
        placeCamera();
        addTitleLabel();
    }

    private void addFloor() {
        // A very flat box works as a floor; its top surface sits at height 0.
        Geometry floor = new Geometry("Floor", new Box(10, 0.05f, 10));
        floor.setLocalTranslation(0, -0.05f, 0);
        Material material = new Material(assetManager, "Common/MatDefs/Light/Lighting.j3md");
        material.setBoolean("UseMaterialColors", true);
        material.setColor("Diffuse", ColorRGBA.LightGray);
        floor.setMaterial(material);
        // The floor only needs to show shadows, not cast them.
        floor.setShadowMode(ShadowMode.Receive);
        rootNode.attachChild(floor);
    }

    private void addModel() {
        // Files in src/main/resources are on the classpath, where assetManager looks.
        Spatial model = assetManager.loadModel("Models/DamagedHelmet.glb");
        // The helmet is centred on its origin with a radius of about 1, so lift it to stand on the floor.
        model.setLocalTranslation(0, 1, 0);
        // The model throws a shadow on the floor and can also shade itself.
        model.setShadowMode(ShadowMode.CastAndReceive);
        rootNode.attachChild(model);
    }

    private DirectionalLight addLights() {
        DirectionalLight sun = new DirectionalLight();
        sun.setDirection(new Vector3f(-0.5f, -1f, -0.5f).normalizeLocal());
        rootNode.addLight(sun);

        // A little ambient light so the floor's shadowed parts are not pure black.
        AmbientLight ambient = new AmbientLight();
        ambient.setColor(ColorRGBA.White.mult(0.3f));
        rootNode.addLight(ambient);
        return sun;
    }

    private void addShadows(DirectionalLight sun) {
        // Lights alone do not make shadows; this renderer draws them after the scene each frame.
        DirectionalLightShadowRenderer shadows =
                new DirectionalLightShadowRenderer(assetManager, SHADOW_MAP_SIZE, SHADOW_SPLITS);
        shadows.setLight(sun);
        viewPort.addProcessor(shadows);
    }

    private void placeCamera() {
        // Start a few metres back, slightly above, looking at the model.
        cam.setLocation(new Vector3f(0, 2, 6));
        cam.lookAt(new Vector3f(0, 1, 0), Vector3f.UNIT_Y);
        // The default fly camera speed is too fast for a small studio.
        flyCam.setMoveSpeed(5);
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
