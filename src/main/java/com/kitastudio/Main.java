package com.kitastudio;

import com.jme3.app.SimpleApplication;
import com.jme3.light.AmbientLight;
import com.jme3.math.ColorRGBA;
import com.kitastudio.camera.AspectRatio;
import com.jme3.math.Vector3f;
import com.jme3.system.AppSettings;
import com.jme3.system.lwjgl.LwjglWindow;
import com.kitastudio.camera.PostProcessing;
import com.kitastudio.io.SettingsStore;
import com.kitastudio.camera.StudioCamera;
import com.kitastudio.io.PhotoExporter;
import com.kitastudio.lights.Equipment;
import com.kitastudio.lights.Lights;
import com.kitastudio.scene.Backdrop;
import com.kitastudio.scene.BuiltInModel;
import com.kitastudio.scene.Floor;
import com.kitastudio.scene.StageSet;
import com.kitastudio.scene.Props;
import com.kitastudio.ui.CameraKeys;
import com.kitastudio.ui.LaunchWindow;
import com.kitastudio.ui.LightKeyControls;
import com.kitastudio.ui.Workspace;
import com.simsilica.lemur.GuiGlobals;
import java.io.File;
import java.util.concurrent.CountDownLatch;
import org.lwjgl.glfw.GLFW;

/** Starts Kita Studio: shows the launch window, then builds the stage and connects every part. */
public class Main extends SimpleApplication {

    // Where the subject stands; lights always aim here.
    private static final Vector3f SUBJECT_CENTRE = new Vector3f(0, 1, 0);

    // What the launch window chose: a saved scene to open, or the picture shape for a new scene.
    private LaunchWindow.Launch launch;
    // Opened once the studio window has closed, so main can show the launch window again.
    private final CountDownLatch closed = new CountDownLatch(1);
    // The engine's own thread, which main waits for before starting another studio window.
    private volatile Thread engineThread;
    // The studio, which handles the window's close button once it is running.
    private Workspace workspace;

    public static void main(String[] args) throws InterruptedException {
        if (System.getProperty("os.name", "").toLowerCase().startsWith("mac")) {
            // macOS: the 3D window must own the first thread, so skip the Swing launcher; closing quits.
            runStudio(new LaunchWindow.Launch(SettingsStore.load(), null, AspectRatio.FREE));
            return;
        }
        // Closing the studio goes back to the launch window; only quitting there ends the program.
        while (true) {
            // Our own launch window replaces the engine's settings dialog.
            LaunchWindow.Launch launch = LaunchWindow.choose();
            if (launch == null) {
                // The user quit from the launch window.
                return;
            }
            Main app = runStudio(launch);
            app.closed.await();
            // The engine shuts its window system down after destroy(); a new window must wait for that.
            app.engineThread.join();
        }
    }

    private static Main runStudio(LaunchWindow.Launch launch) {
        Main app = new Main();
        app.launch = launch;
        app.setSettings(launch.settings());
        app.setShowSettings(false);
        // Started from the main thread, which some systems (macOS) require for the OpenGL window.
        app.start();
        return app;
    }

    // The close button: the studio decides, as it may first ask to save. Runs on the engine thread.
    @Override
    public void requestClose(boolean esc) {
        if (workspace == null || !workspace.isInitialized()) {
            super.requestClose(esc);
            return;
        }
        // The engine asks again every frame while the window's close flag is set, so clear it; the studio calls
        // stop() once the window may close.
        if (context instanceof LwjglWindow window) {
            GLFW.glfwSetWindowShouldClose(window.getWindowHandle(), false);
        }
        workspace.requestClose();
    }

    // Runs on the engine thread when the studio window closes. The latch opens even if shutting down fails,
    // or main would wait forever with no window on screen.
    @Override
    public void destroy() {
        engineThread = Thread.currentThread();
        try {
            super.destroy();
        } finally {
            closed.countDown();
        }
    }

    @Override
    public void simpleInitApp() {
        placeCamera();
        addAmbientLight();

        Floor floor = new Floor(assetManager, rootNode);
        Backdrop backdrop = new Backdrop(assetManager, rootNode, cam);
        StageSet stageSet = new StageSet(assetManager, rootNode, floor);
        Props props = new Props(assetManager, rootNode);
        // The bust first: it is the model for portrait lighting practice.
        props.add(BuiltInModel.MARBLE_BUST);

        // The picture processing comes first in the view's list, then the exporter, so the exporter copies
        // the finished picture with shadows and effects.
        PostProcessing post = new PostProcessing(assetManager, renderManager, viewPort);
        PhotoExporter exporter = new PhotoExporter();
        exporter.attachTo(viewPort);

        StudioCamera studioCamera = new StudioCamera(cam, flyCam, post);
        Lights lights = new Lights(assetManager, rootNode, post, SUBJECT_CENTRE);
        post.setFlareLights(lights);
        // One softbox to start with: front-left of the subject, 3.5 m up, 4 m away.
        lights.add(Equipment.SOFTBOX, -45f, 3.5f, 4f, 0f, true);

        // Lemur must be initialised before any Lemur element is created; it sets up styles and input.
        GuiGlobals.initialize(this);
        workspace = new Workspace(props, lights, studioCamera, post, backdrop, floor, stageSet, exporter,
                settings, launch.scene(), launch.aspect());
        stateManager.attach(workspace);
        stateManager.attach(new CameraKeys(studioCamera));
        new LightKeyControls(inputManager, lights, workspace::getSelectedLight);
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
        // Keep the mouse pointer free for the docks; the fly camera only moves (W A S D). Looking is ViewDragging's.
        flyCam.setDragToRotate(true);
        // The engine's debug counters would cover the shot; they never appear in exports anyway.
        setDisplayStatView(false);
        setDisplayFps(false);
    }
}