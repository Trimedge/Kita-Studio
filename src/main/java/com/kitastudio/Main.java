package com.kitastudio;

import com.jme3.app.LostFocusBehavior;
import com.jme3.app.SimpleApplication;
import com.jme3.light.AmbientLight;
import com.jme3.math.ColorRGBA;
import com.kitastudio.camera.AspectRatio;
import com.jme3.math.Vector3f;
import com.jme3.system.AppSettings;
import com.jme3.system.lwjgl.LwjglWindow;
import com.kitastudio.camera.PostProcessing;
import com.kitastudio.io.AppLog;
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
import com.kitastudio.ui.AppTheme;
import com.kitastudio.ui.CameraKeys;
import com.kitastudio.ui.ErrorWindow;
import com.kitastudio.ui.LaunchWindow;
import com.kitastudio.ui.LoadingWindow;
import com.kitastudio.ui.LightKeyControls;
import com.kitastudio.ui.WindowControl;
import com.kitastudio.ui.Workspace;
import com.simsilica.lemur.GuiGlobals;
import java.io.File;
import java.util.Arrays;
import java.util.concurrent.CountDownLatch;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.lwjgl.glfw.GLFW;
import org.lwjgl.glfw.GLFWWindowIconifyCallback;

/** Starts Kita Studio: shows the launch window, then builds the stage and connects every part. */
public class Main extends SimpleApplication implements WindowControl {

    private static final Vector3f SUBJECT_CENTRE = new Vector3f(0, 1, 0);
    private static final Logger LOG = Logger.getLogger(Main.class.getName());

    private LaunchWindow.Launch launch;
    private final CountDownLatch closed = new CountDownLatch(1);
    // main joins it before starting another studio window.
    private volatile Thread engineThread;
    private Workspace workspace;
    // Engine thread only.
    private boolean hidden;
    private GLFWWindowIconifyCallback iconifyCallback;
    // Null on macOS (no Swing before the 3D window) and once the studio has drawn itself.
    private volatile LoadingWindow loading;
    // Frames drawn since start-up; the loading window closes once the first has reached the screen.
    private int framesShown;

    /** {@code --debug} turns debug mode on for this run, whatever the setting says. */
    public static void main(String[] args) throws InterruptedException {
        AppLog.start(Arrays.asList(args).contains("--debug") || Workspace.isDebugOn(SettingsStore.load()));
        AppLog.setUncaughtListener(ErrorWindow::showUnexpected);
        LOG.info(AppInfo.NAME + " " + AppInfo.VERSION + " on " + System.getProperty("os.name") + " "
                + System.getProperty("os.version") + " (" + System.getProperty("os.arch") + "), Java "
                + System.getProperty("java.version") + (AppLog.isDebug() ? ", debug mode" : ""));
        AppTheme.installFromDisk();
        if (System.getProperty("os.name", "").toLowerCase().startsWith("mac")) {
            // macOS: the 3D window must own the first thread, so skip the Swing launcher; closing quits.
            runStudio(new LaunchWindow.Launch(SettingsStore.load(), null, AspectRatio.FREE), null);
            return;
        }
        // Closing the studio goes back to the launch window; only quitting there ends the program.
        while (true) {
            LaunchWindow.Launch launch = LaunchWindow.choose();
            if (launch == null) {
                return;
            }
            String what = launch.scene() == null ? "Starting a new scene\u2026" : "Opening " + launch.scene().getName()
                    + "\u2026";
            Main app = runStudio(launch, LoadingWindow.show(what));
            app.closed.await();
            // The engine shuts its window system down after destroy(); a new window must wait for that.
            app.engineThread.join();
        }
    }

    private static Main runStudio(LaunchWindow.Launch launch, LoadingWindow loading) {
        Main app = new Main();
        app.launch = launch;
        app.loading = loading;
        app.setSettings(launch.settings());
        app.setShowSettings(false);
        // From the main thread: macOS requires it for the OpenGL window.
        app.start();
        return app;
    }

    // The studio may first ask to save. Runs on the engine thread.
    @Override
    public void requestClose(boolean esc) {
        if (workspace == null || !workspace.isInitialized()) {
            super.requestClose(esc);
            return;
        }
        // The engine asks again every frame while the close flag is set; the studio calls stop() when ready.
        if (context instanceof LwjglWindow window) {
            GLFW.glfwSetWindowShouldClose(window.getWindowHandle(), false);
        }
        if (hidden) {
            // The OS asked to close while hidden: surface the save question.
            show();
        } else if (workspace.hideToTray()) {
            return;
        }
        workspace.requestClose();
    }

    // The engine stops after any error it catches; tell the user why instead of just vanishing.
    @Override
    public void handleError(String errMsg, Throwable t) {
        closeLoading();
        LOG.log(Level.SEVERE, errMsg, t);
        ErrorWindow.showAndWait("Kita Studio has to close",
                "Something went wrong and the studio could not carry on. Scenes you saved are safe; changes since "
                        + "the last save or autosave are lost.", t);
        stop();
    }

    // Engine thread. The latch must open even if shutdown fails, or main waits forever.
    @Override
    public void destroy() {
        engineThread = Thread.currentThread();
        closeLoading();
        try {
            if (iconifyCallback != null && context instanceof LwjglWindow window) {
                GLFW.glfwSetWindowIconifyCallback(window.getWindowHandle(), null);
                iconifyCallback.free();
                iconifyCallback = null;
            }
            super.destroy();
        } finally {
            closed.countDown();
        }
    }

    @Override
    public void hide() {
        if (hidden || !(context instanceof LwjglWindow window)) {
            return;
        }
        hidden = true;
        GLFW.glfwHideWindow(window.getWindowHandle());
        // Keep updating (autosave, off-screen photos) but skip buffer swaps: 20 fps, no CPU spin.
        setLostFocusBehavior(LostFocusBehavior.ThrottleOnLostFocus);
        paused = false;
        context.setAutoFlushFrames(false);
    }

    @Override
    public void show() {
        if (!hidden || !(context instanceof LwjglWindow window)) {
            return;
        }
        long handle = window.getWindowHandle();
        // Restore also un-minimises; it does nothing for a window that is not minimised.
        GLFW.glfwRestoreWindow(handle);
        GLFW.glfwShowWindow(handle);
        GLFW.glfwFocusWindow(handle);
        setLostFocusBehavior(LostFocusBehavior.PauseOnLostFocus);
        context.setAutoFlushFrames(true);
        hidden = false;
    }

    @Override
    public boolean isHidden() {
        return hidden;
    }

    // The second update means the first frame has been swapped onto the screen.
    @Override
    public void simpleUpdate(float tpf) {
        if (loading != null && ++framesShown == 2) {
            closeLoading();
        }
    }

    private void closeLoading() {
        LoadingWindow shown = loading;
        loading = null;
        if (shown != null) {
            shown.close();
        }
    }

    @Override
    public void simpleInitApp() {
        if (loading != null && launch.scene() == null) {
            loading.setStatus("Building the studio\u2026");
        }
        placeCamera();
        addAmbientLight();

        Floor floor = new Floor(assetManager, rootNode);
        Backdrop backdrop = new Backdrop(assetManager, rootNode, cam);
        StageSet stageSet = new StageSet(assetManager, rootNode, floor);
        Props props = new Props(assetManager, rootNode);
        props.add(BuiltInModel.MARBLE_BUST);

        // Post-processing must precede the exporter in the view's list so exports include effects.
        PostProcessing post = new PostProcessing(assetManager, renderManager, viewPort);
        PhotoExporter exporter = new PhotoExporter();
        exporter.attachTo(viewPort);

        StudioCamera studioCamera = new StudioCamera(cam, flyCam, post);
        Lights lights = new Lights(assetManager, rootNode, post, SUBJECT_CENTRE);
        post.setFlareLights(lights);
        lights.add(Equipment.SOFTBOX, -45f, 3.5f, 4f, 0f, true);

        // Must run before any Lemur element is created.
        GuiGlobals.initialize(this);
        workspace = new Workspace(props, lights, studioCamera, post, backdrop, floor, stageSet, exporter,
                settings, this, launch.scene(), launch.aspect());
        stateManager.attach(workspace);
        if (context instanceof LwjglWindow window) {
            // Runs inside glfwPollEvents on the engine thread.
            iconifyCallback = GLFWWindowIconifyCallback.create((handle, iconified) -> {
                if (iconified) {
                    workspace.hideToTray();
                }
            });
            GLFW.glfwSetWindowIconifyCallback(window.getWindowHandle(), iconifyCallback);
        }
        stateManager.attach(new CameraKeys(studioCamera));
        new LightKeyControls(inputManager, lights, workspace::getSelectedLight);
    }

    private void addAmbientLight() {
        AmbientLight ambient = new AmbientLight();
        ambient.setColor(ColorRGBA.White.mult(0.3f));
        rootNode.addLight(ambient);
    }

    private void placeCamera() {
        cam.setLocation(new Vector3f(0, 2, 9));
        cam.lookAt(SUBJECT_CENTRE, Vector3f.UNIT_Y);
        flyCam.setMoveSpeed(5);
        // Keeps the mouse free for the docks; looking is ViewDragging's.
        flyCam.setDragToRotate(true);
        // The engine's debug counters would cover the shot; they never appear in exports anyway.
        setDisplayStatView(false);
        setDisplayFps(false);
    }
}