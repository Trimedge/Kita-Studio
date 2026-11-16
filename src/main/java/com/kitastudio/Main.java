package com.kitastudio;

import com.jme3.app.SimpleApplication;
import com.jme3.light.AmbientLight;
import com.jme3.material.Material;
import com.jme3.math.ColorRGBA;
import com.jme3.math.Vector3f;
import com.jme3.renderer.queue.RenderQueue.ShadowMode;
import com.jme3.scene.Geometry;
import com.jme3.scene.Spatial;
import com.jme3.scene.shape.Box;
import com.jme3.system.AppSettings;
import com.kitastudio.camera.StudioCamera;
import com.kitastudio.io.PngExporter;
import com.kitastudio.lights.Equipment;
import com.kitastudio.lights.Lights;
import com.kitastudio.scene.Backdrop;
import com.kitastudio.ui.CameraKeys;
import com.kitastudio.ui.LightKeyControls;
import com.kitastudio.ui.StudioPanel;
import com.simsilica.lemur.GuiGlobals;

/**
 * Starts Kita Studio: builds the stage, creates each part of the program and connects them.
 * One glTF model stands on a shadowed floor; the side panel controls lights, camera and export.
 */
public class Main extends SimpleApplication {

    // Where the subject stands; lights always aim here.
    private static final Vector3f SUBJECT_CENTRE = new Vector3f(0, 1, 0);

    public static void main(String[] args) {
        Main app = new Main();
        // Defaults for the engine's settings dialog, which stays on as the assignment's launcher.
        // 1280 x 720 leaves room for the side panel; the user can still pick another size.
        AppSettings settings = new AppSettings(true);
        settings.setTitle("Kita Studio");
        settings.setResolution(1280, 720);
        // On Linux Wayland desktops, run the window through XWayland: the settings dialog already does,
        // and keyboard focus and mouse-look are more reliable there. Has no effect on Windows or macOS.
        settings.setX11PlatformPreferred(true);
        app.setSettings(settings);
        app.start();
    }

    @Override
    public void simpleInitApp() {
        addFloor();
        addModel();
        addAmbientLight();
        placeCamera();

        Backdrop backdrop = new Backdrop(assetManager, renderManager, viewPort);
        StudioCamera studioCamera = new StudioCamera(cam, flyCam);
        Lights lights = new Lights(assetManager, rootNode, viewPort, SUBJECT_CENTRE);
        // One softbox to start with: front-left of the subject, 3.5 m up, 4 m away.
        lights.add(Equipment.SOFTBOX, -45f, 3.5f, 4f, 0f, true);
        PngExporter exporter = new PngExporter();
        exporter.attachTo(viewPort);

        // Lemur must be initialised before any Lemur element is created; it sets up styles and input.
        GuiGlobals.initialize(this);
        StudioPanel panel = new StudioPanel(lights, studioCamera, backdrop, exporter);
        stateManager.attach(panel);
        stateManager.attach(new CameraKeys(studioCamera));
        new LightKeyControls(inputManager, lights, panel::getSelected);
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
        model.setLocalTranslation(SUBJECT_CENTRE);
        // The model throws a shadow on the floor and can also shade itself.
        model.setShadowMode(ShadowMode.CastAndReceive);
        rootNode.attachChild(model);
    }

    private void addAmbientLight() {
        // A little ambient light so the floor's shadowed parts are not pure black.
        AmbientLight ambient = new AmbientLight();
        ambient.setColor(ColorRGBA.White.mult(0.3f));
        rootNode.addLight(ambient);
    }

    private void placeCamera() {
        // Start a few metres back, slightly above, looking at the model.
        cam.setLocation(new Vector3f(0, 2, 9));
        cam.lookAt(SUBJECT_CENTRE, Vector3f.UNIT_Y);
        // The default fly camera speed is too fast for a small studio.
        flyCam.setMoveSpeed(5);
        // Keep the mouse pointer free for the panel; hold the left button and drag to look around.
        flyCam.setDragToRotate(true);
        // The engine's debug counters would cover the shot; they never appear in exports anyway.
        setDisplayStatView(false);
        setDisplayFps(false);
    }
}
