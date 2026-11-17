package com.kitastudio.ui;

import com.jme3.app.Application;
import com.jme3.app.SimpleApplication;
import com.jme3.app.state.BaseAppState;
import com.jme3.math.Vector3f;
import com.jme3.scene.Node;
import com.jme3.system.AppSettings;
import com.kitastudio.camera.AspectRatio;
import com.kitastudio.camera.PostProcessing;
import com.kitastudio.camera.Quality;
import com.kitastudio.camera.StudioCamera;
import com.kitastudio.io.PhotoExporter;
import com.kitastudio.io.SceneData;
import com.kitastudio.io.SceneFile;
import com.kitastudio.io.SettingsStore;
import com.kitastudio.lights.Lights;
import com.kitastudio.lights.StudioLight;
import com.kitastudio.scene.Backdrop;
import com.kitastudio.scene.Floor;
import com.kitastudio.scene.StageSet;
import com.kitastudio.scene.Prop;
import com.kitastudio.scene.Props;
import com.simsilica.lemur.Axis;
import com.jme3.math.Vector2f;
import com.jme3.texture.Texture2D;
import com.jme3.texture.plugins.AWTLoader;
import com.simsilica.lemur.component.IconComponent;
import com.simsilica.lemur.Button;
import com.simsilica.lemur.Container;
import com.simsilica.lemur.FillMode;
import com.simsilica.lemur.Label;
import com.simsilica.lemur.Panel;
import com.simsilica.lemur.component.SpringGridLayout;
import com.simsilica.lemur.event.DefaultMouseListener;
import com.simsilica.lemur.event.MouseEventControl;
import com.simsilica.lemur.GuiGlobals;
import com.simsilica.lemur.event.DefaultRawInputListener;
import com.jme3.input.RawInputListener;
import com.jme3.input.event.KeyInputEvent;
import com.simsilica.lemur.Insets3f;
import java.io.File;
import java.io.IOException;
import java.util.List;

/**
 * The studio's interface, laid out like the docked panels of Krita or Adobe's apps:
 * a bar along the top (scene file, framing and export), an icon rail on the left that opens the library
 * dock (objects, backdrops, lighting, settings), an inspector dock on the right (the scene, the selected
 * item's properties, camera and effects), a status bar at the bottom, and the 3D view in the middle.
 * Both docks can be folded away. Everything rearranges itself when the window changes size.
 *
 * It only calls the other parts; it never touches engine lights, nodes or materials (AGENTS.md rule 1).
 */
public class Workspace extends BaseAppState {

    // Taller than its buttons: the extra room shows below them, separating the bar from the docks.
    private static final float TOP_BAR = 60f;
    // Space between groups of controls in the top bar.
    private static final float TOP_BAR_GAP = 14f;
    private static final float STATUS_BAR = 28f;
    private static final float RAIL = 56f;
    private static final float LIBRARY = 300f;
    private static final float INSPECTOR = 330f;
    // Docks sit in front of the framing aids.
    private static final float DOCK_DEPTH = 10f;
    // Export sizes: the longest side in pixels, or 0 for "the size of the view on screen".
    private static final int[] EXPORT_SIZES = {0, 1920, 3840};
    private static final String[] EXPORT_SIZE_NAMES = {"View", "HD", "4K"};
    private static final float[] WHOLE_PICTURE = {0, 0, 1, 1};

    final Props props;
    final Lights lights;
    final StudioCamera camera;
    final PostProcessing post;
    final Backdrop backdrop;
    final Floor floor;
    final StageSet stageSet;
    private final PhotoExporter exporter;
    private final AppSettings settings;
    private Quality quality;

    FileDialogs files;
    private Node gui;
    private Container topBar;
    private Container statusBar;
    private Container rail;
    private Container inspectorRail;
    private Label title;
    private Label status;
    private FramingOverlay framing;
    private LibraryDock library;
    private InspectorDock inspector;
    private Container aspectChoice;
    private Container gridSlot;
    private boolean libraryOpen = true;
    private boolean inspectorOpen = true;
    private int lastWidth;
    private int lastHeight;
    private int exportSize;

    // The scene file being worked on, or null for a new scene that was never saved.
    private File sceneFile;
    // A scene to open as soon as the studio is ready (chosen in the launch window), or null.
    private File startScene;
    // Clicking and dragging objects and lights in the 3D view.
    private final ViewDragging viewDragging = new ViewDragging(this);
    // While a menu or window (Help, bug report) is open, typing must not move the camera or a light.
    // Text boxes see each key first (Lemur listens before us); presses left over are stopped here.
    // Releases still get through, so a key held down when the window opened is not left "stuck".
    private final RawInputListener popupKeyGuard = new DefaultRawInputListener() {
        @Override
        public void onKeyEvent(KeyInputEvent event) {
            if (event.isPressed() && GuiGlobals.getInstance().getPopupState().hasActivePopups()) {
                event.setConsumed();
            }
        }
    };
    // The picture shape a new scene starts with, when no scene is opened.
    private final AspectRatio startAspect;

    // The one item the inspector shows: a Prop, a StudioLight, or nothing.
    private Object selected;

    public Workspace(Props props, Lights lights, StudioCamera camera, PostProcessing post, Backdrop backdrop,
                     Floor floor, StageSet stageSet, PhotoExporter exporter, AppSettings settings, File startScene,
                     AspectRatio startAspect) {
        this.props = props;
        this.lights = lights;
        this.camera = camera;
        this.post = post;
        this.backdrop = backdrop;
        this.floor = floor;
        this.stageSet = stageSet;
        this.exporter = exporter;
        this.settings = settings;
        this.quality = Quality.readFrom(settings);
        this.startScene = startScene;
        this.startAspect = startAspect == null ? AspectRatio.FREE : startAspect;
    }

    /** The light the keyboard moves: the selected item if it is a light, otherwise none. */
    public StudioLight getSelectedLight() {
        return selected instanceof StudioLight light ? light : null;
    }

    @Override
    protected void initialize(Application app) {
        files = new FileDialogs(app);
        gui = ((SimpleApplication) app).getGuiNode();
        // The style (fonts, colours, shapes) must exist before the first element is created.
        StudioStyle.apply(app.getAssetManager());

        framing = new FramingOverlay(gui);
        buildTopBar();
        buildStatusBar();
        library = new LibraryDock(this);
        rail = library.buildRail();
        inspector = new InspectorDock(this);
        inspectorRail = inspector.buildRail();
        for (Panel panel : allPanels()) {
            // Clicks on any dock or bar stop there, so they never turn the camera behind it.
            MouseEventControl.addListenersToSpatial(panel, new DefaultMouseListener());
        }
        // Added after the interface's own mouse listener, so clicks on panels never reach it.
        app.getInputManager().addRawInputListener(viewDragging);
        app.getInputManager().addRawInputListener(popupKeyGuard);

        applyQuality(quality);
        select(props.getAll().isEmpty() ? null : props.getAll().get(0));
        if (startScene != null) {
            openScene(startScene);
            startScene = null;
        } else {
            setFraming(startAspect, false);
        }
    }

    // ----- Bars -----

    private void buildTopBar() {
        // Every control is stretched to the bar's full inner height; with text centred vertically (the
        // style's default), switches, buttons and the title all line up on the same middle line.
        topBar = new Container(new SpringGridLayout(Axis.X, Axis.Y, FillMode.First, FillMode.Even),
                StudioStyle.TOP_BAR);
        Container titles = topBar.addChild(new Container());
        title = titles.addChild(new Label("Kita Studio", StudioStyle.TITLE));
        // The logo before the name, drawn at twice its screen size so it stays sharp.
        Texture2D logo = new Texture2D(new AWTLoader().load(Logo.at(56), true));
        IconComponent mark = new IconComponent(logo, new Vector2f(0.5f, 0.5f), 0f, 0f, 0.01f, false);
        mark.setMargin(10f, 0f);
        title.setIcon(mark);

        Button newScene = topBar.addChild(Widgets.iconButton(Icon.NEW_FILE));
        newScene.addClickCommands(source -> newScene());
        Button open = topBar.addChild(Widgets.iconButton(Icon.FOLDER_OPEN));
        open.addClickCommands(source -> files.openScene(this::openScene));
        Button save = topBar.addChild(Widgets.iconButton(Icon.SAVE));
        save.addClickCommands(source -> saveScene());

        gap();
        Label frame = topBar.addChild(new Label("Frame", StudioStyle.HINT));
        frame.setIcon(Icons.component(Icon.CROP, StudioStyle.MUTED));
        // A little room between the word and the switch it names.
        frame.setInsets(new Insets3f(0, 0, 0, 8));
        aspectChoice = barTrack();
        showAspectChoice();

        // The grid toggle lives in its own slot, so it can be swapped for one in the other look in place.
        gap();
        gridSlot = topBar.addChild(new Container());
        showGridToggle();

        gap();
        Widgets.options(barTrack(), EXPORT_SIZE_NAMES, 0, index -> exportSize = EXPORT_SIZES[index]);
        gap();
        Button export = topBar.addChild(Widgets.button(Icon.DOWNLOAD, "Export", StudioStyle.PRIMARY));
        export.addClickCommands(source -> files.savePhoto(this::export));

        // Help sits at the far right, as in most programs: controls, bug report, credits, version.
        HelpMenu helpMenu = new HelpMenu(this);
        gap();
        Button help = topBar.addChild(Widgets.iconButton(Icon.HELP));
        help.addClickCommands(source -> helpMenu.open(help));
    }

    // An options track for the top bar. Tracks normally keep a gap below them (they sit above cards in
    // the docks); here they get the same small edge as buttons, so every control is the same height.
    private Container barTrack() {
        Container track = Widgets.optionsTrack(topBar);
        track.setInsets(new Insets3f(2, 0, 2, 0));
        return track;
    }

    // Empty space between groups of controls in the top bar.
    private void gap() {
        Container space = topBar.addChild(new Container());
        space.setPreferredSize(new Vector3f(TOP_BAR_GAP, 1, 0));
    }

    private void showAspectChoice() {
        AspectRatio[] ratios = AspectRatio.values();
        String[] names = new String[ratios.length];
        for (int i = 0; i < ratios.length; i++) {
            names[i] = ratios[i].getDisplayName();
        }
        Widgets.options(aspectChoice, names, framing.getAspect().ordinal(), index -> {
            framing.setAspect(ratios[index]);
            layout();
        });
    }

    // The rule-of-thirds button: purple while the grid shows.
    private void showGridToggle() {
        gridSlot.clearChildren();
        Button toggle = gridSlot.addChild(Widgets.button(Icon.GRID, "Thirds",
                framing.isGridOn() ? StudioStyle.CHOSEN : StudioStyle.CHOICE));
        toggle.addClickCommands(source -> {
            framing.setGrid(!framing.isGridOn());
            showGridToggle();
            layout();
        });
    }

    private void buildStatusBar() {
        statusBar = new Container(new SpringGridLayout(Axis.X, Axis.Y, FillMode.First, FillMode.None),
                StudioStyle.STATUS_BAR);
        status = statusBar.addChild(new Label("Ready", StudioStyle.HINT));
        statusBar.addChild(new Label(
                "Drag objects or lights to move them  \u00B7  right-drag or arrows look  \u00B7  W A S D move  \u00B7  J L I K U O move the light",
                StudioStyle.HINT));
    }

    // ----- Scene files -----

    /** Clears the studio back to a fresh scene: the bust and one softbox. */
    void newScene() {
        setScene(SceneSession.fresh(), null);
        status("New scene");
    }

    // Runs on the engine thread (FileDialogs hands the file back with enqueue).
    void openScene(File file) {
        try {
            List<String> problems = setScene(SceneFile.load(file), file);
            SettingsStore.rememberScene(file);
            status(problems.isEmpty() ? "Opened " + file.getName()
                    : "Opened " + file.getName() + "; could not restore: " + String.join(", ", problems));
        } catch (IOException e) {
            status("Could not open " + file.getName() + ": " + e.getMessage());
        }
    }

    // Saves over the scene's file, or asks for one if the scene was never saved.
    private void saveScene() {
        if (sceneFile == null) {
            files.saveScene(this::saveSceneAs);
        } else {
            saveSceneAs(sceneFile);
        }
    }

    // Runs on the engine thread. The scene is noted down now, a small preview of the view is taken from
    // the next frame, and the package (which copies imported models and pictures) is written on another
    // thread, so a big scene does not freeze the studio.
    private void saveSceneAs(File file) {
        status("Saving\u2026");
        SceneData scene = SceneSession.capture(this);
        // The light markers are studio helpers, not part of the picture: hidden for the preview's frame.
        lights.setMarkersShown(false);
        exporter.capture(framing.getCrop(), preview -> {
            lights.setMarkersShown(true);
            Thread writer = new Thread(() -> {
                try {
                    SceneFile.save(scene, preview, file);
                    SettingsStore.rememberScene(file);
                    getApplication().enqueue(() -> {
                        setSceneFile(file);
                        status("Saved " + file.getName());
                    });
                } catch (IOException e) {
                    getApplication().enqueue(() -> status("Could not save: " + e.getMessage()));
                }
            }, "SceneSave");
            writer.start();
        });
    }

    private List<String> setScene(SceneData scene, File file) {
        List<String> problems = SceneSession.apply(this, scene);
        setSceneFile(file);
        library.refresh();
        inspector.refresh();
        select(props.getAll().isEmpty() ? null : props.getAll().get(0));
        layout();
        return problems;
    }

    private void setSceneFile(File file) {
        sceneFile = file;
        String name = file == null ? "Untitled" : file.getName().replace(SceneFile.EXTENSION, "");
        title.setText("Kita Studio  \u00B7  " + name);
    }

    // ----- Shared services for the docks -----

    void status(String message) {
        status.setText(message);
    }

    Object selected() {
        return selected;
    }

    /** Shows {@code item} (a Prop, a StudioLight, or null) in the inspector and marks it in the scene list. */
    void select(Object item) {
        selected = item;
        inspector.showSelection();
    }

    /** Call after anything is added to or removed from the scene. */
    void sceneChanged() {
        if (selected instanceof Prop prop && !props.getAll().contains(prop)
                || selected instanceof StudioLight light && !lights.getAll().contains(light)) {
            selected = null;
        }
        inspector.showSelection();
    }

    AspectRatio aspect() {
        return framing.getAspect();
    }

    boolean isThirdsOn() {
        return framing.isGridOn();
    }

    /** Sets the crop and grid, for example from a saved scene, and updates their buttons. */
    void setFraming(AspectRatio aspect, boolean thirds) {
        framing.setAspect(aspect);
        framing.setGrid(thirds);
        showAspectChoice();
        showGridToggle();
    }

    Quality quality() {
        return quality;
    }

    /** Changes the preview quality right away and remembers it for next time. */
    void setQuality(Quality newQuality) {
        quality = newQuality;
        quality.writeTo(settings);
        SettingsStore.save(settings);
        applyQuality(quality);
    }

    AppSettings settings() {
        return settings;
    }

    /** Applies new window settings (size, full screen, vertical sync) by restarting the display. */
    void applyDisplay() {
        SettingsStore.save(settings);
        getApplication().setSettings(settings);
        getApplication().restart();
        status("Display settings applied");
    }

    void setLibraryOpen(boolean open) {
        libraryOpen = open;
        layout();
    }

    boolean isLibraryOpen() {
        return libraryOpen;
    }

    void setInspectorOpen(boolean open) {
        inspectorOpen = open;
        layout();
    }

    boolean isInspectorOpen() {
        return inspectorOpen;
    }

    void setFrameRateShown(boolean shown) {
        ((SimpleApplication) getApplication()).setDisplayFps(shown);
    }

    // Shadow detail goes to the lights; edge smoothing to the picture processing (AGENTS.md rule 5).
    private void applyQuality(Quality q) {
        lights.setShadowDetail(q.getShadowMapSize(), q.hasSmoothShadowEdges());
        post.setAntiAliasing(q.hasAntiAliasing());
    }

    // ----- Export -----

    // Runs on the engine thread. Exports always use full quality (AGENTS.md rule 5): switch to High for the
    // frame that is captured, then straight back to the chosen preview quality.
    private void export(File file) {
        status("Exporting\u2026");
        Quality preview = quality;
        applyQuality(Quality.HIGH);
        // The light markers help in the studio but do not belong in the photo.
        lights.setMarkersShown(false);
        if (exportSize == 0) {
            exporter.export(file, framing.getCrop(),
                    () -> getApplication().enqueue(() -> {
                        applyQuality(preview);
                        lights.setMarkersShown(true);
                    }),
                    message -> getApplication().enqueue(() -> status(message)));
        } else {
            exportLarge(file, preview);
        }
    }

    // Bigger than the screen: for one frame the 3D view draws into an off-screen picture of the export size,
    // framed exactly like the crop in the view, then everything goes back to the window.
    private void exportLarge(File file, Quality preview) {
        float[] crop = framing.getCrop();
        com.jme3.renderer.Camera view = getApplication().getCamera();
        float viewWidth = (view.getViewPortRight() - view.getViewPortLeft()) * view.getWidth();
        float viewHeight = (view.getViewPortTop() - view.getViewPortBottom()) * view.getHeight();
        float shape = (crop[2] * viewWidth) / (crop[3] * viewHeight);
        int width = shape >= 1 ? exportSize : Math.round(exportSize * shape);
        int height = shape >= 1 ? Math.round(exportSize / shape) : exportSize;

        post.changeView(() -> {
            exporter.renderOffScreen(width, height);
            camera.beginExportFrame(width, height, crop[3]);
        });
        backdrop.fitView();
        exporter.export(file, WHOLE_PICTURE,
                () -> getApplication().enqueue(() -> {
                    layout(() -> {
                        exporter.renderToScreen();
                        camera.endExportFrame();
                    });
                    applyQuality(preview);
                    lights.setMarkersShown(true);
                }),
                message -> getApplication().enqueue(() -> status(message)));
    }

    // The window's size, read from the interface's own camera: the 3D camera is temporarily resized
    // during large exports, but the interface camera always matches the window.
    int windowWidth() {
        return getApplication().getGuiViewPort().getCamera().getWidth();
    }

    int windowHeight() {
        return getApplication().getGuiViewPort().getCamera().getHeight();
    }

    // ----- Layout -----

    @Override
    public void update(float tpf) {
        // The window can be resized at any time; rearrange the docks when it is.
        int width = windowWidth();
        int height = windowHeight();
        if (width != lastWidth || height != lastHeight) {
            lastWidth = width;
            lastHeight = height;
            layout();
        }
        inspector.update();
        library.update();
    }

    /** Places every bar and dock for the current window size, then fits the 3D view into the space left. */
    void layout() {
        layout(null);
    }

    // {@code alsoDuringViewChange}, if given, runs while the picture processing is out of the view.
    private void layout(Runnable alsoDuringViewChange) {
        float width = windowWidth();
        float height = windowHeight();
        float middleHeight = height - TOP_BAR - STATUS_BAR;
        if (width <= 0 || middleHeight <= 0) {
            return;
        }

        place(topBar, 0, height, width, TOP_BAR);
        place(statusBar, 0, STATUS_BAR, width, STATUS_BAR);
        place(rail, 0, height - TOP_BAR, RAIL, middleHeight);
        library.markRail();

        float viewLeft = RAIL;
        if (libraryOpen) {
            place(library.panel(), RAIL, height - TOP_BAR, LIBRARY, middleHeight);
            viewLeft += LIBRARY;
        } else {
            library.panel().removeFromParent();
        }

        // The right side mirrors the left: an icon rail at the window's edge, the dock just inside it.
        place(inspectorRail, width - RAIL, height - TOP_BAR, RAIL, middleHeight);
        inspector.markRail();
        float viewRight = width - RAIL;
        if (inspectorOpen) {
            place(inspector.panel(), viewRight - INSPECTOR, height - TOP_BAR, INSPECTOR, middleHeight);
            viewRight -= INSPECTOR;
        } else {
            inspector.panel().removeFromParent();
        }

        float left = viewLeft / width;
        float right = viewRight / width;
        float bottom = STATUS_BAR / height;
        float top = (height - TOP_BAR) / height;
        post.changeView(() -> {
            if (alsoDuringViewChange != null) {
                alsoDuringViewChange.run();
            }
            camera.setViewArea(left, right, bottom, top);
        });
        // Restarting the picture processing resets the picture's shape; set the lens again.
        camera.setFocalLength(camera.getFocalLength());
        backdrop.fitView();
        framing.layout(viewLeft, STATUS_BAR, viewRight - viewLeft, middleHeight);
    }

    // Lemur panels hang down from their top-left corner; y counts up from the bottom of the window.
    private void place(Panel panel, float x, float top, float panelWidth, float panelHeight) {
        panel.setPreferredSize(new Vector3f(panelWidth, panelHeight, 0));
        panel.setLocalTranslation(x, top, DOCK_DEPTH);
        if (panel.getParent() == null) {
            gui.attachChild(panel);
        }
    }

    private Panel[] allPanels() {
        return new Panel[] {topBar, statusBar, rail, library.panel(), inspector.panel(), inspectorRail};
    }

    @Override
    protected void onEnable() {
        layout();
    }

    @Override
    protected void onDisable() {
        for (Panel panel : allPanels()) {
            panel.removeFromParent();
        }
    }

    @Override
    protected void cleanup(Application app) {
        app.getInputManager().removeRawInputListener(viewDragging);
        app.getInputManager().removeRawInputListener(popupKeyGuard);
    }
}
