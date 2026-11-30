package com.kitastudio.ui;

import com.jme3.app.Application;
import com.jme3.app.SimpleApplication;
import com.jme3.app.state.BaseAppState;
import com.jme3.math.Quaternion;
import com.jme3.math.Ray;
import com.jme3.math.Vector3f;
import com.jme3.renderer.RenderManager;
import com.jme3.scene.Node;
import com.jme3.system.AppSettings;
import com.kitastudio.camera.AspectRatio;
import com.kitastudio.camera.CompositionGuide;
import com.kitastudio.camera.LookUpTable;
import com.kitastudio.camera.PostProcessing;
import com.kitastudio.camera.Quality;
import com.kitastudio.camera.SavedView;
import com.kitastudio.camera.SavedViews;
import com.kitastudio.camera.StudioCamera;
import com.kitastudio.io.AppLog;
import com.kitastudio.io.CubeFile;
import com.kitastudio.io.ExportOptions;
import com.kitastudio.io.PhotoExporter;
import com.kitastudio.io.PictureDetails;
import com.kitastudio.io.PictureFormat;
import com.kitastudio.io.LookData;
import com.kitastudio.io.SceneData;
import com.kitastudio.io.SceneJson;
import com.kitastudio.io.SceneFile;
import com.kitastudio.io.QuickPhotos;
import com.kitastudio.io.SettingsStore;
import com.kitastudio.lights.Lights;
import com.kitastudio.lights.LightSettings;
import com.kitastudio.lights.StudioLight;
import com.kitastudio.scene.Backdrop;
import com.kitastudio.scene.Floor;
import com.kitastudio.scene.StageSet;
import com.kitastudio.scene.Prop;
import com.kitastudio.scene.Props;
import com.kitastudio.scene.SceneNotes;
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
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.logging.Level;
import java.util.logging.Logger;

/** The studio's interface: top bar, library and inspector docks, status bar and the 3D view (AGENTS.md rule 1). */
public class Workspace extends BaseAppState {

    // Extra room below the buttons separates the bar from the docks.
    private static final float TOP_BAR = 60f;
    private static final float TOP_BAR_GAP = 14f;
    private static final float STATUS_BAR = 28f;
    private static final float RAIL = 56f;
    // Fits the longest names ("Backdrops", "Comments").
    private static final float LABELLED_RAIL = 84f;
    private static final String RAIL_LABELS_SETTING = "KitaRailLabels";
    // Contents are laid out for these minimum widths.
    static final float LIBRARY = 300f;
    private static final float INSPECTOR = 330f;
    // Also bounds the 3D view's narrowest width.
    private static final float MAX_DOCK = 640f;
    private static final float MIN_VIEW = 400f;
    private static final String LIBRARY_WIDTH_SETTING = "KitaLibraryWidth";
    private static final String INSPECTOR_WIDTH_SETTING = "KitaInspectorWidth";
    private static final float DOCK_DEPTH = 10f;
    // In front of the docks so they win a click on the edge.
    private static final float GRIP_DEPTH = 11f;
    private static final float[] WHOLE_PICTURE = {0, 0, 1, 1};
    private static final String ORBIT_SETTING = "KitaOrbitSelected";
    // The local account, set on the launcher's Settings page; it signs comments.
    static final String ACCOUNT_NAME_SETTING = "KitaAccountName";
    static final String ACCOUNT_EMAIL_SETTING = "KitaAccountEmail";
    // Made once per installation; the prefix leaves room for online accounts ("kita:", an OIDC issuer) later.
    private static final String ACCOUNT_ID_SETTING = "KitaAccountId";
    // Debug mode: Kita Studio's own details in the log, stack traces in error messages, Logs in the menu.
    static final String DEBUG_SETTING = "KitaDebug";
    private static final Logger LOG = Logger.getLogger(Workspace.class.getName());
    // The launcher sets these too.
    static final String AUTOSAVE_SETTING = "KitaAutosave";
    static final String TRAY_SETTING = "KitaTray";
    static final String AUTOSAVE_MINUTES_SETTING = "KitaAutosaveMinutes";
    // Stored as "off" so a missing setting means shadows on.
    static final String SHADOWS_OFF_SETTING = "KitaShadowsOff";
    static final int[] AUTOSAVE_MINUTES = {1, 2, 5, 10};
    private static final int DEFAULT_AUTOSAVE_MINUTES = 5;
    // Retry delay when autosave is due while busy.
    private static final float AUTOSAVE_RETRY = 5f;
    private static final DateTimeFormatter CLOCK = DateTimeFormatter.ofPattern("HH:mm");
    // Undo waits this long after the last click, key or scroll, so one slider drag or typed word is one step.
    private static final float HISTORY_PAUSE = 0.4f;
    // Undo snapshots leave the camera's position out (looking around is not an edit), so it is fixed here.
    private static final float[] SNAPSHOT_POSITION = {0, 0, 0};
    private static final float[] SNAPSHOT_ROTATION = {0, 0, 0, 1};
    // The - and = keys step through these, the focal lengths of common prime lenses.
    private static final float[] PRIME_LENSES = {14, 24, 35, 50, 85, 135, 200};
    static final float ROLL_STEP_DEGREES = 5f;

    final Props props;
    final Lights lights;
    final StudioCamera camera;
    final PostProcessing post;
    final Backdrop backdrop;
    final Floor floor;
    final StageSet stageSet;
    final SavedViews views = new SavedViews();
    // Set only while the open tab shows its own lights: the lights Main and every other tab use.
    List<LightSettings> sharedLights;
    final SceneNotes notes = new SceneNotes();
    private final PhotoExporter exporter;
    private final AppSettings settings;
    private final WindowControl window;
    private Quality quality;

    FileDialogs files;
    private Node gui;
    private Container topBar;
    private Container statusBar;
    private Container rail;
    private Container inspectorRail;
    private Label title;
    private Label status;
    private Label frameRate;
    private boolean frameRateShown;
    private int countedFrames;
    private float countedTime;
    private FramingOverlay framing;
    private MoveGizmo gizmo;
    private TurnSizeHandles handles;
    // mainCamera: where Main stood when another tab was opened.
    private CameraTabs cameraTabs;
    private SavedView openCamera;
    private SavedView mainCamera;
    // Reused every frame for the gizmo (AGENTS.md rule 3).
    private final Vector3f gizmoCentre = new Vector3f();
    private LibraryDock library;
    private InspectorDock inspector;
    private Container aspectSlot;
    private FramingMenu framingMenu;
    private GuideMenu guideMenu;
    private Container guideSlot;
    private CompositionGuide lastGuide = CompositionGuide.THIRDS;
    // Undo and looks re-add LUT layers often, so recent tables are kept; only the last few, so tables no
    // layer uses any more are freed (the engine deletes a texture once nothing holds it).
    private static final int KEPT_LUTS = 6;
    private final Map<String, LookUpTable> luts = new LinkedHashMap<>(16, 0.75f, true) {
        @Override
        protected boolean removeEldestEntry(Map.Entry<String, LookUpTable> eldest) {
            return size() > KEPT_LUTS;
        }
    };
    private Container markerSlot;
    private Container planSlot;
    private StudioPlan plan;
    private Container autosaveSlot;
    private boolean libraryOpen = true;
    private boolean inspectorOpen = true;
    private float libraryWidth;
    private float inspectorWidth;
    private DockGrip libraryGrip;
    private DockGrip inspectorGrip;
    private boolean layoutPending;
    private int lastWidth;
    private int lastHeight;
    // 0 = the view's size on screen.
    private int exportSize;
    private ExportOptions exportOptions = new ExportOptions(PictureFormat.PNG, 0.9f);
    private boolean includeShotDetails = true;
    // Stays set for a whole batch.
    private boolean takingPicture;
    // The 3D view's size in pixels when last seen with a real size.
    private float lastViewWidth = 1280f;
    private float lastViewHeight = 720f;
    // Null when tray mode is off or the icon could not be added.
    private TrayMode tray;
    private ExportDialog exportDialog;
    private GettingStarted gettingStarted;

    private File sceneFile;
    // Counts scenes opened or started, so a save that finishes after the scene was replaced leaves the new one alone.
    private int sceneNumber;
    // Last saved state: autosave and close-to-save compare against it.
    private String savedState;
    // Prevents a second close dialog.
    private Container closeDialog;
    // True while a scene file is being written; a second save would write the same ".part" file at once.
    private boolean saving;
    // Read once from the settings, as update() checks them every frame.
    private boolean autosaveOn;
    private int autosaveMinutes;
    private float autosaveCountdown;
    private File startScene;
    private final ViewDragging viewDragging = new ViewDragging(this);
    // Stops key presses reaching the camera or a light while a popup is open; releases pass so keys never stick.
    private final RawInputListener popupKeyGuard = new DefaultRawInputListener() {
        @Override
        public void onKeyEvent(KeyInputEvent event) {
            if (event.isPressed() && GuiGlobals.getInstance().getPopupState().hasActivePopups()) {
                event.setConsumed();
            }
        }
    };
    private final Shortcuts shortcuts = new Shortcuts(this);
    private final UndoHistory history = new UndoHistory();
    private float historyCountdown = -1f;
    private HelpMenu helpMenu;
    private final ProblemDialogs problemDialogs = new ProblemDialogs(this);
    private PopupLayer popupLayer;
    private final AspectRatio startAspect;

    private Object selected;

    public Workspace(Props props, Lights lights, StudioCamera camera, PostProcessing post, Backdrop backdrop,
                     Floor floor, StageSet stageSet, PhotoExporter exporter, AppSettings settings,
                     WindowControl window, File startScene, AspectRatio startAspect) {
        this.window = window;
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
        this.autosaveOn = settings.getBoolean(AUTOSAVE_SETTING);
        this.autosaveMinutes = knownInterval(settings.getInteger(AUTOSAVE_MINUTES_SETTING));
        this.autosaveCountdown = autosaveMinutes * 60f;
        this.libraryWidth = clampDock(settings.getInteger(LIBRARY_WIDTH_SETTING), LIBRARY, MAX_DOCK);
        this.inspectorWidth = clampDock(settings.getInteger(INSPECTOR_WIDTH_SETTING), INSPECTOR, MAX_DOCK);
    }

    /** The light the keyboard moves: the selected item if it is an unlocked light, otherwise none. */
    public StudioLight getSelectedLight() {
        return selected instanceof StudioLight light && !light.isLocked() ? light : null;
    }

    /** True while the mouse moves something in the 3D view or on the plan, or looks around; shortcuts wait. */
    boolean isDraggingInView() {
        return viewDragging.isActive() || plan.isDragging();
    }

    @Override
    protected void initialize(Application app) {
        files = new FileDialogs(app);
        gui = ((SimpleApplication) app).getGuiNode();
        // The style (fonts, colours, shapes) must exist before the first element is created.
        StudioStyle.apply(app.getAssetManager());
        // Errors on other threads (saving, exporting, file dialogs) and in queued tasks are shown here once the
        // studio is up. A failure while showing one is only logged, so errors cannot set off more errors.
        AppLog.setUncaughtListener(error -> app.enqueue(() -> {
            try {
                showError("Something went wrong", "Kita Studio ran into an unexpected problem. Save your work "
                        + "under a new name to be safe.", error);
            } catch (RuntimeException e) {
                LOG.log(Level.SEVERE, "Could not show an error message", e);
            }
        }));

        framing = new FramingOverlay(gui);
        gizmo = new MoveGizmo(gui, app.getAssetManager(), camera);
        handles = new TurnSizeHandles(gui, app.getAssetManager(), camera);
        // Before the top bar, whose Plan button shows whether it is open.
        plan = new StudioPlan(this);
        buildTopBar();
        buildStatusBar();
        cameraTabs = new CameraTabs(this);
        library = new LibraryDock(this);
        rail = library.buildRail();
        inspector = new InspectorDock(this);
        inspectorRail = inspector.buildRail();
        libraryGrip = new DockGrip(this::resizeLibrary, this::rememberDockWidths);
        inspectorGrip = new DockGrip(this::resizeInspector, this::rememberDockWidths);
        // After the inspector's scrolling page, so menus and windows draw above it.
        popupLayer = new PopupLayer(app);
        gettingStarted = new GettingStarted(this);
        for (Panel panel : allPanels()) {
            // Clicks on any dock or bar stop there, so they never turn the camera behind it.
            MouseEventControl.addListenersToSpatial(panel, new DefaultMouseListener());
        }
        // Added after the interface's own mouse listener, so clicks on panels never reach it.
        app.getInputManager().addRawInputListener(viewDragging);
        app.getInputManager().addRawInputListener(popupKeyGuard);
        app.getInputManager().addRawInputListener(shortcuts);
        // Escape deselects instead of closing the program without saving.
        if (app.getInputManager().hasMapping(SimpleApplication.INPUT_MAPPING_EXIT)) {
            app.getInputManager().deleteMapping(SimpleApplication.INPUT_MAPPING_EXIT);
        }

        applyQuality(quality, areShadowsOn());
        if (isTrayOn()) {
            startTray(false);
        }
        select(props.getAll().isEmpty() ? null : props.getAll().get(0));
        if (startScene != null) {
            openScene(startScene);
            startScene = null;
        } else {
            setFraming(startAspect, null, 0);
            resetHistory();
            savedState = SceneJson.snapshot(fileCapture());
        }
    }

    private void buildTopBar() {
        // Filling the inner height keeps centred text on one middle line.
        topBar = new Container(new SpringGridLayout(Axis.X, Axis.Y, FillMode.First, FillMode.Even),
                StudioStyle.TOP_BAR);
        Container titles = topBar.addChild(new Container());
        title = titles.addChild(new Label("Kita Studio", StudioStyle.TITLE));
        // Drawn at twice screen size so it stays sharp.
        Texture2D logo = new Texture2D(new AWTLoader().load(Logo.at(56), true));
        IconComponent mark = new IconComponent(logo, new Vector2f(0.5f, 0.5f), 0f, 0f, 0.01f, false);
        mark.setMargin(10f, 0f);
        title.setIcon(mark);

        Button newScene = topBar.addChild(Widgets.iconButton(Icon.NEW_FILE));
        newScene.addClickCommands(source -> newScene());
        Button open = topBar.addChild(Widgets.iconButton(Icon.FOLDER_OPEN));
        open.addClickCommands(source -> openSceneFile());
        Button save = topBar.addChild(Widgets.iconButton(Icon.SAVE));
        save.addClickCommands(source -> saveScene());
        Button undo = topBar.addChild(Widgets.iconButton(Icon.UNDO));
        undo.addClickCommands(source -> undo());
        Button redo = topBar.addChild(Widgets.iconButton(Icon.REDO));
        redo.addClickCommands(source -> redo());
        gap();
        autosaveSlot = topBar.addChild(new Container());
        showAutosaveToggle();

        gap();
        Label frame = topBar.addChild(new Label("Frame", StudioStyle.HINT));
        frame.setIcon(Icons.component(Icon.CROP, StudioStyle.MUTED));
        frame.setInsets(new Insets3f(0, 0, 0, 8));
        // Own slot so it can be rebuilt in place.
        framingMenu = new FramingMenu(this);
        aspectSlot = topBar.addChild(new Container());
        showAspectChoice();

        gap();
        guideMenu = new GuideMenu(this);
        guideSlot = topBar.addChild(new Container());
        showGuideChoice();
        markerSlot = topBar.addChild(new Container());
        showMarkerToggle();
        planSlot = topBar.addChild(new Container());
        showPlanToggle();

        gap();
        exportDialog = new ExportDialog(this);
        Button export = topBar.addChild(Widgets.button(Icon.DOWNLOAD, "Export", StudioStyle.PRIMARY));
        export.addClickCommands(source -> exportPhoto());

        helpMenu = new HelpMenu(this);
        gap();
        // It holds more than help (getting started, bug report, credits, about), so a menu icon, not a question mark.
        Button more = topBar.addChild(Widgets.iconButton(Icon.MENU));
        more.addClickCommands(source -> helpMenu.open(more));
    }

    private void gap() {
        Container space = topBar.addChild(new Container());
        space.setPreferredSize(new Vector3f(TOP_BAR_GAP, 1, 0));
    }

    private void showAspectChoice() {
        aspectSlot.clearChildren();
        Button choice = aspectSlot.addChild(Widgets.button(Icon.CHEVRON_DOWN, framing.getAspect().getDisplayName(),
                StudioStyle.CHOICE));
        choice.addClickCommands(source -> framingMenu.open(choice));
    }

    ExportOptions exportOptions() {
        return exportOptions;
    }

    int exportSize() {
        return exportSize;
    }

    boolean isShotDetailsOn() {
        return includeShotDetails;
    }

    void setExportFormat(PictureFormat format) {
        exportOptions = new ExportOptions(format, exportOptions.jpgQuality());
    }

    /** @param size the longest side in pixels, or 0 for the size of the view on screen */
    void setExportSize(int size) {
        exportSize = size;
    }

    void setJpgQuality(float quality) {
        exportOptions = new ExportOptions(exportOptions.format(), quality);
    }

    void setShotDetails(boolean include) {
        includeShotDetails = include;
    }

    private void showGuideChoice() {
        guideSlot.clearChildren();
        CompositionGuide guide = framing.getGuide();
        Button choice = guideSlot.addChild(Widgets.button(Icon.GRID,
                guide == null ? "Guides" : guide.getDisplayName(),
                guide == null ? StudioStyle.CHOICE : StudioStyle.CHOSEN));
        choice.addClickCommands(source -> guideMenu.open(choice));
    }

    private void showMarkerToggle() {
        markerSlot.clearChildren();
        boolean shown = lights.areMarkersVisible();
        Button toggle = markerSlot.addChild(Widgets.button(shown ? Icon.EYE : Icon.EYE_OFF, "Lights",
                shown ? StudioStyle.CHOSEN : StudioStyle.CHOICE));
        toggle.addClickCommands(source -> toggleLightShapes());
    }

    private void showPlanToggle() {
        planSlot.clearChildren();
        boolean open = plan.isOpen();
        Button toggle = planSlot.addChild(Widgets.button(Icon.MAP, "Plan",
                open ? StudioStyle.CHOSEN : StudioStyle.CHOICE));
        toggle.addClickCommands(source -> setPlanOpen(!plan.isOpen()));
    }

    void setPlanOpen(boolean open) {
        plan.setOpen(open);
        showPlanToggle();
    }

    /** The crop's share of the 3D view's width, from 0 to 1. */
    float cropWidthShare() {
        return framing.getCrop()[2];
    }

    /** The plan's picture is drawn and written on a background thread from a copy of the scene. */
    void exportPlan() {
        // Mid-batch the lights shown may be another view's.
        if (busy()) {
            return;
        }
        PlanDrawing.Plan snapshot = plan.capture(false);
        String title = !notes.getTitle().isBlank() ? notes.getTitle()
                : sceneFile != null ? sceneFile.getName().replace(SceneFile.EXTENSION, "") : "Untitled scene";
        PictureDetails details = pictureDetails();
        files.savePlan(file -> {
            status("Exporting the plan\u2026");
            Thread writer = new Thread(() -> {
                PhotoExporter.Outcome outcome = PhotoExporter.write(PlanDrawing.picture(snapshot, title), file,
                        new ExportOptions(PictureFormat.PNG, 1f), details);
                getApplication().enqueue(() -> {
                    if (outcome.done()) {
                        status(outcome.message());
                    } else {
                        showError("Could not export the plan", outcome.message(), null);
                    }
                });
            }, "PlanExport");
            writer.start();
        });
    }

    // Untitled scenes wait for their first save.
    private void showAutosaveToggle() {
        autosaveSlot.clearChildren();
        Button toggle = autosaveSlot.addChild(Widgets.button(Icon.HISTORY, "Autosave",
                autosaveOn ? StudioStyle.CHOSEN : StudioStyle.CHOICE));
        toggle.addClickCommands(source -> setAutosaveOn(!autosaveOn));
    }

    boolean isAutosaveOn() {
        return autosaveOn;
    }

    void setAutosaveOn(boolean on) {
        autosaveOn = on;
        settings.putBoolean(AUTOSAVE_SETTING, on);
        SettingsStore.save(settings);
        autosaveCountdown = autosaveMinutes * 60f;
        showAutosaveToggle();
        if (!on) {
            status("Autosave off");
        } else if (sceneFile == null) {
            status("Autosave on: save the scene once, then it saves itself every " + autosaveMinutes + " min");
        } else {
            status("Autosave on: saves " + sceneFile.getName() + " every " + autosaveMinutes + " min");
        }
    }

    int autosaveMinutes() {
        return autosaveMinutes;
    }

    void setAutosaveMinutes(int minutes) {
        autosaveMinutes = knownInterval(minutes);
        settings.putInteger(AUTOSAVE_MINUTES_SETTING, autosaveMinutes);
        SettingsStore.save(settings);
        autosaveCountdown = autosaveMinutes * 60f;
    }

    static int knownInterval(int minutes) {
        for (int each : AUTOSAVE_MINUTES) {
            if (each == minutes) {
                return minutes;
            }
        }
        return DEFAULT_AUTOSAVE_MINUTES;
    }

    private void autosave() {
        autosaveCountdown = autosaveMinutes * 60f;
        if (sceneFile == null) {
            return;
        }
        // An export changes the view for a frame, and a drag is half done: try again shortly.
        if (takingPicture || saving || isDraggingInView()) {
            autosaveCountdown = AUTOSAVE_RETRY;
            return;
        }
        SceneData scene = fileCapture();
        if (!SceneJson.snapshot(scene).equals(savedState)) {
            writeScene(scene, sceneFile, true, null);
        }
    }

    void toggleGuide() {
        setGuide(framing.getGuide() == null ? lastGuide : null);
    }

    void setGuide(CompositionGuide guide) {
        if (guide != null) {
            lastGuide = guide;
        }
        framing.setGuide(guide, framing.getTurn());
        showGuideChoice();
        layout();
    }

    void turnGuide() {
        framing.setGuide(framing.getGuide(), framing.getTurn() + 1);
        layout();
    }

    void toggleLightShapes() {
        lights.setMarkersVisible(!lights.areMarkersVisible());
        showMarkerToggle();
    }

    void toggleTripod() {
        camera.setLocked(!camera.isLocked());
        inspector.refresh();
        status(camera.isLocked() ? "Tripod locked" : "Tripod free to move");
    }

    void toggleFlatView() {
        setFlatView(!camera.isFlat());
        inspector.refresh();
    }

    void setFlatView(boolean on) {
        camera.setFlat(on);
        status(on ? "Flat view: no perspective. Depth blur, Contact shadows and Haze are off" : "Perspective view");
    }

    void rollCamera(float degrees) {
        if (camera.isLocked()) {
            status("Tripod locked: free it to roll the camera");
            return;
        }
        camera.roll((float) Math.toRadians(degrees));
        float now = (float) Math.toDegrees(camera.getRoll());
        status(Math.abs(now) < 0.5f ? "Camera level"
                : String.format(Locale.ROOT, "Camera rolled %.0f\u00B0 %s", Math.abs(now), now > 0 ? "right" : "left"));
    }

    void levelCamera() {
        if (camera.isLocked()) {
            status("Tripod locked: free it to level the camera");
            return;
        }
        camera.levelHorizon();
        status("Camera level");
    }

    void showShortcuts() {
        helpMenu.showShortcuts();
    }

    private void buildStatusBar() {
        statusBar = new Container(new SpringGridLayout(Axis.X, Axis.Y, FillMode.First, FillMode.None),
                StudioStyle.STATUS_BAR);
        status = statusBar.addChild(new Label("Ready", StudioStyle.HINT));
        statusBar.addChild(new Label(
                "Drag objects or lights to move them  \u00B7  right-drag or arrows look  \u00B7  W A S D move  \u00B7  J L I K U O move the light  \u00B7  F1 shortcuts",
                StudioStyle.HINT));
        frameRate = statusBar.addChild(new Label("", StudioStyle.HINT));
        frameRate.setInsets(new Insets3f(2, 16, 2, 0));
    }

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
            showError("Could not open the scene", "Could not open " + file.getName() + ": " + e.getMessage(), e);
        }
    }

    void saveScene() {
        saveScene(null);
    }

    private void saveScene(Runnable after) {
        if (sceneFile == null) {
            files.saveScene(file -> saveSceneAs(file, after));
        } else {
            saveSceneAs(sceneFile, after);
        }
    }

    void saveSceneAs() {
        files.saveScene(file -> saveSceneAs(file, null));
    }

    /** Asks to save first unless everything is saved. Engine thread. */
    public void requestClose() {
        // The window's own close button can shut it too, so ask Lemur whether it is still open.
        if (closeDialog != null && GuiGlobals.getInstance().getPopupState().isPopup(closeDialog)) {
            return;
        }
        if (SceneJson.snapshot(fileCapture()).equals(savedState)) {
            getApplication().stop();
            return;
        }
        String name = sceneFile == null ? "this new scene" : sceneFile.getName().replace(SceneFile.EXTENSION, "");
        // Three equal buttons: narrower and "Don't save" with its icon no longer fits its third.
        float width = 460f;
        closeDialog = Widgets.showDialog("Save before closing?", width, dialog -> {
            Label question = dialog.addChild(new Label("Save the changes to " + name
                    + "? Without saving, they are lost.", StudioStyle.HINT));
            question.setMaxWidth(width - 2 * Widgets.DIALOG_PADDING);
            Button cancel = Widgets.button(Icon.CLOSE, "Cancel", StudioStyle.CHOICE);
            cancel.addClickCommands(source -> closeCloseDialog());
            Button discard = Widgets.button(Icon.TRASH, "Don't save", StudioStyle.CHOICE);
            discard.addClickCommands(source -> {
                closeCloseDialog();
                getApplication().stop();
            });
            Button save = Widgets.button(Icon.SAVE, "Save", StudioStyle.PRIMARY);
            Widgets.buttonRow(dialog, width, cancel, discard, save);
            save.addClickCommands(source -> {
                closeCloseDialog();
                // Closes only once the file is written; a failed or cancelled save leaves the studio open.
                saveScene(() -> getApplication().stop());
            });
        });
    }

    private void closeCloseDialog() {
        GuiGlobals.getInstance().getPopupState().closePopup(closeDialog);
        closeDialog = null;
    }

    void openSceneFile() {
        files.openScene(this::openScene);
    }

    void exportPhoto() {
        if (!busy()) {
            exportDialog.open();
        }
    }

    void exportToFile() {
        if (busy()) {
            return;
        }
        files.savePhoto("Export picture", exportOptions.format(), file -> {
            if (busy()) {
                return;
            }
            takingPicture = true;
            status("Exporting\u2026");
            takePicture((crop, onCaptured) -> exporter.export(file, exportOptions, pictureDetails(), crop,
                            onCaptured, outcome -> getApplication().enqueue(() -> pictureTaken(outcome))),
                    () -> takingPicture = false);
        });
    }

    void copyPicture() {
        if (busy()) {
            return;
        }
        takingPicture = true;
        status("Copying\u2026");
        takePicture((crop, onCaptured) -> exporter.copyToClipboard(crop, onCaptured,
                        outcome -> getApplication().enqueue(() -> pictureTaken(outcome))),
                () -> takingPicture = false);
    }

    // Engine thread.
    private void pictureTaken(PhotoExporter.Outcome outcome) {
        if (outcome.done()) {
            gettingStarted.exported();
            status(outcome.message());
            tellTray(outcome.message());
        } else {
            photoFailed("Could not export the picture", outcome.message(), null);
        }
    }

    /** Saves the shot as a PNG in Pictures/KitaStudio and copies it. Engine thread. */
    void quickPhoto() {
        if (busy()) {
            tellTray("Wait until the export has finished.");
            return;
        }
        File file;
        try {
            file = QuickPhotos.nextFile(QuickPhotos.folder(), LocalDateTime.now());
        } catch (IOException e) {
            photoFailed("Could not save the photo", "Could not create " + QuickPhotos.folder() + ": "
                    + e.getMessage(), e);
            return;
        }
        takingPicture = true;
        status("Taking a photo\u2026");
        ExportOptions png = new ExportOptions(PictureFormat.PNG, exportOptions.jpgQuality());
        takePicture((crop, onCaptured) -> exporter.exportAndCopy(file, png, pictureDetails(), crop, onCaptured,
                        outcome -> getApplication().enqueue(() -> pictureTaken(outcome))),
                () -> takingPicture = false);
    }

    boolean isTrayOn() {
        return settings.getBoolean(TRAY_SETTING);
    }

    void setTrayOn(boolean on) {
        settings.putBoolean(TRAY_SETTING, on);
        SettingsStore.save(settings);
        if (on) {
            startTray(true);
        } else {
            stopTray();
            status("Tray mode off");
        }
    }

    // Never hides without a shown icon, so the user cannot be stranded.
    private void startTray(boolean announce) {
        if (tray != null || !TrayMode.isSupported()) {
            return;
        }
        // The tray's menu runs on the AWT thread; everything it asks for goes through enqueue (AGENTS rule 4).
        Application app = getApplication();
        TrayMode icon = new TrayMode(() -> app.enqueue(this::quickPhoto), () -> app.enqueue(window::show),
                () -> app.enqueue(this::quitFromTray));
        if (!icon.add()) {
            status("The tray icon could not be added; closing the window quits as usual.");
            return;
        }
        tray = icon;
        if (announce) {
            status("Tray mode on: closing or minimising hides the studio in the tray");
        }
    }

    private void stopTray() {
        if (tray != null) {
            tray.remove();
            tray = null;
        }
    }

    /** Hides the window if the tray icon is showing; false means the caller should close instead. Engine thread. */
    public boolean hideToTray() {
        if (tray == null) {
            return false;
        }
        window.hide();
        tray.showHiddenNotice();
        return true;
    }

    // Calls requestClose directly, so Main cannot hide the window again; the save question shows on the window.
    private void quitFromTray() {
        window.show();
        requestClose();
    }

    void exportSavedViews() {
        if (busy()) {
            return;
        }
        // A copy, so removing a view mid-batch changes nothing.
        syncOpenCamera();
        List<SavedView> all = List.copyOf(views.getAll());
        if (all.isEmpty()) {
            status("No saved views yet: add a camera tab with + first.");
            return;
        }
        files.savePhoto("Export saved views (each file gets the view's name)", exportOptions.format(), base -> {
            if (!busy()) {
                exportViews(all, base);
            }
        });
    }

    // Engine thread; taken, finished and failures are only touched there.
    private void exportViews(List<SavedView> all, File base) {
        takingPicture = true;
        SavedView start = new SavedView("", camera.getPosition(), camera.getRotation(), camera.getFocalLength(),
                aspect(), null);
        // Views with their own lights swap them in for their picture; the open tab's lights come back after.
        List<LightSettings> startLights = lights.captureAll();
        boolean swap = sharedLights != null || all.stream().anyMatch(view -> view.getLights() != null);
        List<LightSettings> shared = !swap ? null : sharedLights != null ? sharedLights : startLights;
        if (swap && selected instanceof StudioLight) {
            // Its light is rebuilt for every view.
            select(null);
        }
        Set<String> taken = new HashSet<>();
        int[] finished = {0};
        List<String> failures = new ArrayList<>();
        exportView(all, 0, base, start, shared, startLights, taken, outcome -> {
            finished[0]++;
            if (outcome.done()) {
                gettingStarted.exported();
            } else {
                failures.add(outcome.message());
            }
            if (finished[0] == all.size()) {
                int n = all.size();
                if (failures.isEmpty()) {
                    status("Exported " + n + " views to " + base.getParentFile().getName());
                } else {
                    showError("Some views were not exported", "Exported " + (n - failures.size()) + " of " + n
                            + " views. " + String.join(" ", failures), null);
                }
            }
        });
    }

    // One at a time: the exporter holds a single request. Null shared: every view uses the lights shown.
    private void exportView(List<SavedView> all, int index, File base, SavedView start, List<LightSettings> shared,
                            List<LightSettings> startLights, Set<String> taken, Consumer<PhotoExporter.Outcome> tally) {
        if (index == all.size()) {
            views.moveCamera(start, camera);
            setAspect(start.getAspect());
            if (shared != null) {
                lights.replaceAll(startLights);
                inspector.showSceneItems();
            }
            inspector.refresh();
            takingPicture = false;
            return;
        }
        SavedView view = all.get(index);
        views.moveCamera(view, camera);
        if (shared != null) {
            lights.replaceAll(view.getLights() == null ? shared : view.getLights());
            inspector.showSceneItems();
        }
        // Also lays the view out again, so the crop below is the view's own.
        setAspect(view.getAspect());
        status("Exporting view " + (index + 1) + " of " + all.size() + "\u2026");
        File file = exportOptions.format().fileForView(base, view.getName(), taken);
        takePicture((crop, onCaptured) -> exporter.export(file, exportOptions, pictureDetails(), crop, onCaptured,
                        outcome -> getApplication().enqueue(() -> tally.accept(outcome))),
                () -> exportView(all, index + 1, base, start, shared, startLights, taken, tally));
    }

    // Exports and copies change quality and view for a frame.
    private boolean busy() {
        if (takingPicture) {
            status("Wait until the export has finished.");
        }
        return takingPicture;
    }

    private PictureDetails pictureDetails() {
        return includeShotDetails ? new PictureDetails(notes.getTitle(), notes.getPhotographer(), notes.getCopyright(),
                notes.getDescription(), ShotDetails.describe(camera, post, lights.getAll(), aspect())) : null;
    }

    // Engine thread.
    private void saveSceneAs(File file, Runnable after) {
        // The preview capture would replace an export's request, which then never finishes.
        if (busy()) {
            return;
        }
        if (saving) {
            status("Still saving; try again in a moment.");
            return;
        }
        writeScene(fileCapture(), file, false, after);
    }

    // Runs on the engine thread; the package is written on another thread so a big scene does not freeze the studio.
    private void writeScene(SceneData scene, File file, boolean auto, Runnable after) {
        saving = true;
        String state = SceneJson.snapshot(scene);
        int savingScene = sceneNumber;
        status(auto ? "Autosaving\u2026" : "Saving\u2026");
        lights.setMarkersShown(false);
        exporter.capture(framing.getCrop(), preview -> {
            lights.setMarkersShown(true);
            Thread writer = new Thread(() -> {
                try {
                    SceneFile.save(scene, preview, file);
                    SettingsStore.rememberScene(file);
                    getApplication().enqueue(() -> {
                        saving = false;
                        // A new or opened scene replaced this one while it was written: leave that one alone.
                        if (savingScene == sceneNumber) {
                            setSceneFile(file);
                            savedState = state;
                            autosaveCountdown = autosaveMinutes * 60f;
                        }
                        status(auto ? "Autosaved " + file.getName() + " at " + LocalTime.now().format(CLOCK)
                                : "Saved " + file.getName());
                        if (after != null) {
                            after.run();
                        }
                    });
                } catch (IOException e) {
                    getApplication().enqueue(() -> {
                        saving = false;
                        if (auto) {
                            // Every few minutes: a window each time would get in the way, so only the status bar.
                            LOG.log(Level.WARNING, "Could not autosave " + file, e);
                            status("Could not autosave: " + e.getMessage());
                        } else {
                            showError("Could not save the scene", "Could not save " + file.getName() + ": "
                                    + e.getMessage(), e);
                        }
                    });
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
        resetHistory();
        historyCountdown = -1f;
        sceneNumber++;
        openCamera = null;
        sharedLights = null;
        mainCamera = null;
        cameraTabs.refresh();
        savedState = SceneJson.snapshot(fileCapture());
        autosaveCountdown = autosaveMinutes * 60f;
        return problems;
    }

    private void setSceneFile(File file) {
        sceneFile = file;
        String name = file == null ? "Untitled" : file.getName().replace(SceneFile.EXTENSION, "");
        title.setText("Kita Studio  \u00B7  " + name);
    }

    /** Repaints the open studio from the palette just chosen. Engine thread. */
    void applyTheme() {
        StudioStyle.paint(AppTheme.current());
        StudioStyle.rebuildStyles();
        StudioStyle.refreshTree(gui);
        Node popupNode = GuiGlobals.getInstance().getPopupState().getGuiNode();
        if (popupNode != null && popupNode != gui) {
            StudioStyle.refreshTree(popupNode);
        }
        ScrollingPage.refreshAll();
    }

    void status(String message) {
        status.setText(message);
        // A trail of what the user did, for debug mode.
        LOG.fine(message);
        noteActivity();
    }

    /** Logs it and tells the user in a window; {@code error} may be null. Engine thread. */
    void showError(String headline, String message, Throwable error) {
        LOG.log(Level.WARNING, message, error);
        status.setText(message);
        problemDialogs.showError(headline, message, error);
    }

    // A Lemur window would be invisible while the studio is hidden, so the tray icon says it instead.
    private void photoFailed(String headline, String message, Throwable error) {
        if (tray != null && window.isHidden()) {
            LOG.log(Level.WARNING, message, error);
            status.setText(message);
            tray.showMessage(message, true);
        } else {
            showError(headline, message, error);
        }
    }

    private void tellTray(String message) {
        if (tray != null && window.isHidden()) {
            tray.showMessage(message, false);
        }
    }

    /** Help menu, in debug mode. */
    void showLogs() {
        problemDialogs.showLogs();
    }

    /** Whether the settings ask for debug mode; {@code --debug} also turns it on. */
    public static boolean isDebugOn(AppSettings settings) {
        return settings.getBoolean(DEBUG_SETTING);
    }

    /** Engine thread. */
    LookUpTable loadLut(File file) throws IOException {
        String key = file.getAbsolutePath() + "@" + file.lastModified();
        LookUpTable lut = luts.get(key);
        if (lut == null) {
            CubeFile.Table table = CubeFile.read(file);
            lut = new LookUpTable(table.title(), file.getAbsoluteFile(), table.size(), table.domainMin(),
                    table.domainMax(), table.values());
            luts.put(key, lut);
        }
        return lut;
    }

    Object selected() {
        return selected;
    }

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
        noteActivity();
    }

    void removeSelected() {
        boolean locked = selected instanceof Prop prop && prop.isLocked()
                || selected instanceof StudioLight light && light.isLocked();
        if (locked) {
            status("Locked: unlock it in the scene list to remove it");
            return;
        }
        if (selected instanceof Prop prop) {
            props.remove(prop);
            status("Removed " + prop.getName());
        } else if (selected instanceof StudioLight light) {
            lights.remove(light);
            status("Removed " + light.getName());
        } else {
            return;
        }
        sceneChanged();
    }

    void setLocked(Object item, boolean locked) {
        String name;
        if (item instanceof Prop prop) {
            props.setLocked(prop, locked);
            name = prop.getName();
        } else if (item instanceof StudioLight light) {
            lights.setLocked(light, locked);
            name = light.getName();
        } else {
            return;
        }
        sceneChanged();
        status((locked ? "Locked " : "Unlocked ") + name);
    }

    void noteActivity() {
        historyCountdown = HISTORY_PAUSE;
    }

    void undo() {
        // An export batch swaps views' lights in and out; undo would restore into the middle of it.
        if (busy()) {
            return;
        }
        // An action from just now may not be recorded yet.
        recordHistory();
        String state = history.undo();
        if (state == null) {
            status("Nothing to undo");
        } else {
            restore(state, "Undone");
        }
    }

    void redo() {
        if (busy()) {
            return;
        }
        recordHistory();
        String state = history.redo();
        if (state == null) {
            status("Nothing to redo");
        } else {
            restore(state, "Redone");
        }
    }

    private void recordHistory() {
        historyCountdown = -1f;
        SceneData scene = historyCapture();
        gettingStarted.check(scene);
        history.record(SceneJson.snapshot(scene));
    }

    // A new or opened scene: undo starts here, and so does what the checklist counts as a change.
    private void resetHistory() {
        SceneData scene = historyCapture();
        gettingStarted.setBaseline(scene);
        history.reset(SceneJson.snapshot(scene));
    }

    private String snapshot() {
        return SceneJson.snapshot(historyCapture());
    }

    private SceneData historyCapture() {
        SceneData scene = SceneSession.capture(this);
        scene.position = SNAPSHOT_POSITION;
        scene.rotation = SNAPSHOT_ROTATION;
        return scene;
    }

    /** Help menu. */
    void showGettingStarted() {
        gettingStarted.open();
    }

    /** A look from outside the Effects tab, such as a pack's. */
    void useLook(LookData look) {
        inspector.useLook(look);
    }

    private void restore(String state, String done) {
        // Selection is kept by position in the list, because restoring may replace the objects themselves.
        int propIndex = selected instanceof Prop prop ? props.getAll().indexOf(prop) : -1;
        int lightIndex = selected instanceof StudioLight light ? lights.getAll().indexOf(light) : -1;
        List<String> problems;
        try {
            problems = SceneSession.restore(this, SceneJson.fromSnapshot(state));
        } catch (IOException e) {
            showError("Could not undo", "Could not undo: " + e.getMessage(), e);
            return;
        }
        // Undo replaces the saved views with copies; the open tab is found again by name.
        openCamera = openCamera == null ? null : views.find(openCamera.getName());
        if (openCamera == null) {
            mainCamera = null;
        }
        cameraTabs.refresh();
        history.settle(snapshot());
        library.refresh();
        inspector.refresh();
        select(propIndex >= 0 && propIndex < props.getAll().size() ? props.getAll().get(propIndex)
                : lightIndex >= 0 && lightIndex < lights.getAll().size() ? lights.getAll().get(lightIndex) : null);
        layout();
        status(problems.isEmpty() ? done : done + "; could not restore: " + String.join(", ", problems));
        // The status message counts as activity, but nothing new happened.
        historyCountdown = -1f;
    }

    void goToView(int index) {
        if (index < views.getAll().size()) {
            showCamera(views.getAll().get(index));
        }
    }

    AspectRatio aspect() {
        return framing.getAspect();
    }

    CompositionGuide guide() {
        return framing.getGuide();
    }

    int guideTurn() {
        return framing.getTurn();
    }

    void setFraming(AspectRatio aspect, CompositionGuide guide, int turn) {
        framing.setAspect(aspect);
        framing.setGuide(guide, turn);
        if (guide != null) {
            lastGuide = guide;
        }
        showAspectChoice();
        showGuideChoice();
    }

    void setAspect(AspectRatio aspect) {
        framing.setAspect(aspect);
        showAspectChoice();
        layout();
    }

    SavedView openCamera() {
        return openCamera;
    }

    /** Opens {@code view}'s tab, or Main for null; the tab left keeps its camera. Ignores the tripod lock. */
    void showCamera(SavedView view) {
        if (busy() || view == openCamera) {
            return;
        }
        if (openCamera == null) {
            mainCamera = new SavedView("Main", camera.getPosition(), camera.getRotation(), camera.getFocalLength(),
                    aspect(), null);
        } else {
            syncOpenCamera();
        }
        openCamera = view;
        showLightsOf(view);
        SavedView destination = view == null ? mainCamera : view;
        if (destination != null) {
            views.moveCamera(destination, camera);
            setAspect(destination.getAspect());
        }
        cameraTabs.refresh();
        inspector.refresh();
        status("Camera \u201C" + (view == null ? "Main" : view.getName()) + "\u201D"
                + (sharedLights != null ? ", with its own lights" : ""));
    }

    void newCamera() {
        if (busy()) {
            return;
        }
        syncOpenCamera();
        if (openCamera == null) {
            mainCamera = new SavedView("Main", camera.getPosition(), camera.getRotation(), camera.getFocalLength(),
                    aspect(), null);
        }
        openCamera = views.save(null, camera, aspect());
        showLightsOf(openCamera);
        cameraTabs.refresh();
        inspector.refresh();
        status("New camera \u201C" + openCamera.getName() + "\u201D: move it to set up its angle");
    }

    void removeOpenCamera() {
        if (busy() || openCamera == null) {
            return;
        }
        SavedView removed = openCamera;
        openCamera = null;
        showLightsOf(null);
        if (mainCamera != null) {
            views.moveCamera(mainCamera, camera);
            setAspect(mainCamera.getAspect());
        }
        views.remove(removed);
        cameraTabs.refresh();
        inspector.refresh();
        status("Removed camera \u201C" + removed.getName() + "\u201D");
    }

    void renameOpenCamera(String name) {
        if (openCamera == null) {
            return;
        }
        SavedView renamed = views.rename(openCamera, name);
        if (renamed == openCamera) {
            status("Kept the name \u201C" + openCamera.getName() + "\u201D: the new name is blank or already used");
            return;
        }
        openCamera = renamed;
        cameraTabs.refresh();
        status("Renamed camera to \u201C" + renamed.getName() + "\u201D");
    }

    /** Gives the open saved view its own copy of the lights, or drops it to use the shared lights again. */
    void setOwnLights(boolean own) {
        if (openCamera == null || own == (sharedLights != null)) {
            return;
        }
        if (busy()) {
            inspector.refresh();
            return;
        }
        String name = openCamera.getName();
        if (own) {
            sharedLights = lights.captureAll();
            openCamera = views.setLights(openCamera, sharedLights);
            status("\u201C" + name + "\u201D has its own lights now: changing them leaves the other cameras alone");
        } else {
            openCamera = views.setLights(openCamera, null);
            replaceLights(sharedLights);
            sharedLights = null;
            status("\u201C" + name + "\u201D uses the shared lights again");
        }
        cameraTabs.refresh();
        inspector.refresh();
    }

    private void syncOpenCamera() {
        if (openCamera != null) {
            openCamera = views.update(openCamera, camera, aspect());
            if (sharedLights != null) {
                openCamera = views.setLights(openCamera, lights.captureAll());
            }
        }
    }

    // Call after openCamera changed; the tab left must already be synced.
    private void showLightsOf(SavedView view) {
        List<LightSettings> own = view == null ? null : view.getLights();
        if (own != null) {
            if (sharedLights == null) {
                sharedLights = lights.captureAll();
            }
            replaceLights(own);
        } else if (sharedLights != null) {
            replaceLights(sharedLights);
            sharedLights = null;
        }
    }

    // A selected light stays selected by its place in the list, as undo does.
    private void replaceLights(List<LightSettings> settings) {
        int lightIndex = selected instanceof StudioLight light ? lights.getAll().indexOf(light) : -1;
        lights.replaceAll(settings);
        if (lightIndex >= 0) {
            selected = lightIndex < lights.getAll().size() ? lights.getAll().get(lightIndex) : null;
        }
        inspector.showSceneItems();
    }

    // Main is always saved as the scene's own camera, whichever tab is open.
    private SceneData fileCapture() {
        syncOpenCamera();
        SceneData scene = SceneSession.capture(this);
        if (openCamera != null && mainCamera != null) {
            Vector3f where = mainCamera.getPosition();
            Quaternion facing = mainCamera.getRotation();
            scene.position = new float[] {where.x, where.y, where.z};
            scene.rotation = new float[] {facing.getX(), facing.getY(), facing.getZ(), facing.getW()};
            scene.focalLength = mainCamera.getFocalLength();
            scene.aspect = mainCamera.getAspect().getId();
            scene.aspectWidth = mainCamera.getAspect().getWidth();
            scene.aspectHeight = mainCamera.getAspect().getHeight();
        }
        return scene;
    }

    /** Focuses on the surface the camera sees, not the object's middle. */
    void focusOnSelected() {
        if (!(selected instanceof Prop prop)) {
            status("Select an object to focus on it.");
            return;
        }
        Vector3f target = props.centreOf(prop, new Vector3f());
        Vector3f eye = camera.getPosition();
        Ray ray = new Ray(eye, target.subtract(eye).normalizeLocal());
        if (props.pick(ray) == prop) {
            target.set(ray.getDirection()).multLocal(props.getPickDistance()).addLocal(eye);
        }
        camera.focusOn(target);
        inspector.refresh();
        // status() also counts as activity, so undo records the new focus.
        status(String.format(Locale.ROOT, "Focused on %s, %.1f m away", prop.getName(), camera.getFocusDistance()));
    }

    /** Steps through the focal lengths photographers buy primes in; {@code direction} is +1 or -1. */
    void stepFocalLength(int direction) {
        float now = camera.getFocalLength();
        float next = now;
        for (int i = 0; i < PRIME_LENSES.length; i++) {
            float lens = PRIME_LENSES[direction > 0 ? i : PRIME_LENSES.length - 1 - i];
            if (direction > 0 ? lens > now + 0.5f : lens < now - 0.5f) {
                next = lens;
                break;
            }
        }
        camera.setFocalLength(next);
        inspector.refresh();
        status(String.format(Locale.ROOT, "Lens: %.0f mm", camera.getFocalLength()));
    }

    /** One third stop; +1 closes down (higher f-number, less blur). */
    void stepAperture(int direction) {
        float[] stops = StudioCamera.APERTURES;
        int nearest = 0;
        for (int i = 1; i < stops.length; i++) {
            if (Math.abs(stops[i] - camera.getAperture()) < Math.abs(stops[nearest] - camera.getAperture())) {
                nearest = i;
            }
        }
        camera.setAperture(stops[Math.max(0, Math.min(stops.length - 1, nearest + direction))]);
        inspector.refresh();
        status("Aperture: " + StudioCamera.apertureName(camera.getAperture()));
    }

    void toggleLockSelected() {
        if (selected instanceof Prop prop) {
            setLocked(prop, !prop.isLocked());
        } else if (selected instanceof StudioLight light) {
            setLocked(light, !light.isLocked());
        } else {
            status("Select an object or light to lock it.");
        }
    }

    /** Like Tab in Photoshop: hides both docks for a bigger view, or brings them both back. */
    void toggleDocks() {
        boolean show = !libraryOpen || !inspectorOpen;
        libraryOpen = show;
        inspectorOpen = show;
        layout();
    }

    Quality quality() {
        return quality;
    }

    void setQuality(Quality newQuality) {
        quality = newQuality;
        quality.writeTo(settings);
        SettingsStore.save(settings);
        applyQuality(quality, areShadowsOn());
    }

    boolean areShadowsOn() {
        return !settings.getBoolean(SHADOWS_OFF_SETTING);
    }

    void setShadowsOn(boolean on) {
        settings.putBoolean(SHADOWS_OFF_SETTING, !on);
        SettingsStore.save(settings);
        applyQuality(quality, on);
    }

    AppSettings settings() {
        return settings;
    }

    boolean isOrbitOn() {
        return settings.getBoolean(ORBIT_SETTING);
    }

    void setOrbitOn(boolean on) {
        settings.putBoolean(ORBIT_SETTING, on);
        SettingsStore.save(settings);
    }

    /** The account name comments are signed with; the computer's user name until one is set in the launcher. */
    String accountName() {
        String saved = settings.getString(ACCOUNT_NAME_SETTING);
        return saved == null || saved.isBlank() ? System.getProperty("user.name", "") : saved.strip();
    }

    /** Empty when none is set. */
    String accountEmail() {
        String saved = settings.getString(ACCOUNT_EMAIL_SETTING);
        return saved == null ? "" : saved.strip();
    }

    /** Which account comments belong to: "local:" and a random ID, made on first use and kept in the settings. */
    String accountId() {
        String saved = settings.getString(ACCOUNT_ID_SETTING);
        if (saved == null || saved.isBlank()) {
            saved = "local:" + UUID.randomUUID();
            settings.putString(ACCOUNT_ID_SETTING, saved);
            SettingsStore.save(settings);
        }
        return saved;
    }

    boolean areRailLabelsShown() {
        return settings.getBoolean(RAIL_LABELS_SETTING);
    }

    void setRailLabelsShown(boolean shown) {
        settings.putBoolean(RAIL_LABELS_SETTING, shown);
        SettingsStore.save(settings);
        layout();
    }

    private float railWidth() {
        return areRailLabelsShown() ? LABELLED_RAIL : RAIL;
    }

    boolean orbitTarget(Vector3f store) {
        if (!isOrbitOn() || !(selected instanceof Prop prop)) {
            return false;
        }
        props.centreOf(prop, store);
        return true;
    }

    /** Whether a window point (pixels from the bottom left) is over the 3D view, not a dock or bar. */
    boolean isOverView(float x, float y) {
        com.jme3.renderer.Camera view = getApplication().getCamera();
        float shareX = x / view.getWidth();
        float shareY = y / view.getHeight();
        return shareX >= view.getViewPortLeft() && shareX <= view.getViewPortRight()
                && shareY >= view.getViewPortBottom() && shareY <= view.getViewPortTop() && !plan.covers(x, y);
    }

    MoveGizmo gizmo() {
        return gizmo;
    }

    TurnSizeHandles handles() {
        return handles;
    }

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

    boolean isFrameRateShown() {
        return frameRateShown;
    }

    /** The engine's own counter is hidden under the status bar, so the studio shows its own. */
    void setFrameRateShown(boolean shown) {
        frameRateShown = shown;
        countedFrames = 0;
        countedTime = 0f;
        frameRate.setText(shown ? "\u2026 fps" : "");
    }

    // Twice-a-second average, so it does not flicker.
    private void countFrame(float tpf) {
        countedFrames++;
        countedTime += tpf;
        if (countedTime >= 0.5f) {
            frameRate.setText(Math.round(countedFrames / countedTime) + " fps");
            countedFrames = 0;
            countedTime = 0f;
        }
    }

    // Shadow detail goes to the lights; edge smoothing and blur samples to the picture processing (AGENTS.md rule 5).
    private void applyQuality(Quality q, boolean shadows) {
        lights.setShadowsOn(shadows);
        lights.setShadowDetail(q.getShadowMapSize(), q.hasSmoothShadowEdges());
        post.setAntiAliasing(q.hasAntiAliasing());
        post.setBlurSamples(q.getBlurSamples());
    }

    private interface Shot {
        void request(float[] crop, Runnable onCaptured);
    }

    // Engine thread; captures at High quality with shadows (AGENTS.md rule 5), then switches back.
    private void takePicture(Shot shot, Runnable then) {
        Quality preview = quality;
        applyQuality(Quality.HIGH, true);
        lights.setMarkersShown(false);
        if (exportSize == 0 && !window.isHidden()) {
            shot.request(framing.getCrop(), () -> getApplication().enqueue(() -> {
                applyQuality(preview, areShadowsOn());
                lights.setMarkersShown(true);
                then.run();
            }));
            return;
        }

        // Bigger than the screen, or the window is hidden: for one frame the 3D view draws into an off-screen
        // picture.
        float[] crop = framing.getCrop();
        com.jme3.renderer.Camera view = getApplication().getCamera();
        float viewWidth = (view.getViewPortRight() - view.getViewPortLeft()) * view.getWidth();
        float viewHeight = (view.getViewPortTop() - view.getViewPortBottom()) * view.getHeight();
        // A minimised window can report 0 x 0, which would make the picture's shape NaN.
        if (viewWidth < 1f || viewHeight < 1f) {
            viewWidth = lastViewWidth;
            viewHeight = lastViewHeight;
        }
        float shape = (crop[2] * viewWidth) / (crop[3] * viewHeight);
        int longSide = exportSize != 0 ? exportSize
                : Math.round(Math.max(crop[2] * viewWidth, crop[3] * viewHeight));
        // A hidden or minimised window may report a tiny size.
        if (longSide < 256) {
            longSide = 1920;
        }
        int width = shape >= 1 ? longSide : Math.round(longSide * shape);
        int height = shape >= 1 ? Math.round(longSide / shape) : longSide;

        post.changeView(() -> {
            exporter.renderOffScreen(width, height);
            camera.beginExportFrame(width, height, crop[3]);
        });
        backdrop.fitView();
        shot.request(WHOLE_PICTURE, () -> getApplication().enqueue(() -> {
            layout(() -> {
                exporter.renderToScreen();
                camera.endExportFrame();
            });
            applyQuality(preview, areShadowsOn());
            lights.setMarkersShown(true);
            then.run();
        }));
    }

    // Read from the interface camera: the 3D camera is resized during large exports.
    int windowWidth() {
        return getApplication().getGuiViewPort().getCamera().getWidth();
    }

    int windowHeight() {
        return getApplication().getGuiViewPort().getCamera().getHeight();
    }

    @Override
    public void update(float tpf) {
        int width = windowWidth();
        int height = windowHeight();
        if (width != lastWidth || height != lastHeight) {
            lastWidth = width;
            lastHeight = height;
            layout();
        }
        // Not during an export, when the camera is resized. Kept for photos taken while the window is minimised.
        if (!takingPicture) {
            com.jme3.renderer.Camera view = getApplication().getCamera();
            float shownWidth = (view.getViewPortRight() - view.getViewPortLeft()) * view.getWidth();
            float shownHeight = (view.getViewPortTop() - view.getViewPortBottom()) * view.getHeight();
            if (shownWidth >= 1f && shownHeight >= 1f) {
                lastViewWidth = shownWidth;
                lastViewHeight = shownHeight;
            }
        }
        // A dock edge was dragged: laid out once per frame, however many moves arrived.
        if (layoutPending) {
            layoutPending = false;
            layout();
        }
        Vector3f gizmoAt = null;
        // Lights only move: their turn follows the subject and they have no size.
        boolean propHandles = false;
        if (selected instanceof Prop prop && !prop.isLocked()) {
            gizmoAt = props.centreOf(prop, gizmoCentre);
            propHandles = true;
        } else if (selected instanceof StudioLight light && !light.isLocked()) {
            gizmoAt = lights.positionOf(light, gizmoCentre);
        }
        gizmo.update(gizmoAt);
        handles.update(propHandles ? gizmoAt : null);
        inspector.update(tpf);
        library.update(tpf);
        if (frameRateShown) {
            countFrame(tpf);
        }
        exportDialog.update();
        // An export frame narrows the lens for a moment; the plan would draw that.
        if (!takingPicture) {
            plan.update(tpf);
        }
        popupLayer.update(tpf);
        // Mid-export the lights may be another view's; record once the batch is done.
        if (historyCountdown >= 0f && !takingPicture) {
            historyCountdown -= tpf;
            if (historyCountdown < 0f) {
                recordHistory();
            }
        }
        if (autosaveOn) {
            autosaveCountdown -= tpf;
            if (autosaveCountdown <= 0f) {
                autosave();
            }
        }
    }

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
        place(rail, 0, height - TOP_BAR, railWidth(), middleHeight);
        library.markRail();

        // A small window shrinks the library first; the user's widths are kept for later.
        float libraryShown = libraryOpen ? libraryWidth : 0f;
        float inspectorShown = inspectorOpen ? inspectorWidth : 0f;
        float over = libraryShown + inspectorShown - (width - 2 * railWidth() - MIN_VIEW);
        if (over > 0f && libraryOpen) {
            float give = Math.min(over, libraryShown - LIBRARY);
            libraryShown -= give;
            over -= give;
        }
        if (over > 0f && inspectorOpen) {
            inspectorShown -= Math.min(over, inspectorShown - INSPECTOR);
        }

        float viewLeft = railWidth();
        if (libraryOpen) {
            place(library.panel(), railWidth(), height - TOP_BAR, libraryShown, middleHeight);
            viewLeft += libraryShown;
            placeGrip(libraryGrip, viewLeft, height - TOP_BAR, middleHeight);
        } else {
            library.panel().removeFromParent();
            libraryGrip.panel().removeFromParent();
        }

        place(inspectorRail, width - railWidth(), height - TOP_BAR, railWidth(), middleHeight);
        inspector.markRail();
        float viewRight = width - railWidth();
        if (inspectorOpen) {
            place(inspector.panel(), viewRight - inspectorShown, height - TOP_BAR, inspectorShown, middleHeight);
            viewRight -= inspectorShown;
            placeGrip(inspectorGrip, viewRight, height - TOP_BAR, middleHeight);
        } else {
            inspector.panel().removeFromParent();
            inspectorGrip.panel().removeFromParent();
        }

        float left = viewLeft / width;
        float right = viewRight / width;
        float bottom = STATUS_BAR / height;
        float top = (height - TOP_BAR - CameraTabs.HEIGHT) / height;
        place(cameraTabs.panel(), viewLeft, height - TOP_BAR, viewRight - viewLeft, CameraTabs.HEIGHT);
        cameraTabs.show(viewRight - viewLeft);
        post.changeView(() -> {
            if (alsoDuringViewChange != null) {
                alsoDuringViewChange.run();
            }
            camera.setViewArea(left, right, bottom, top);
        });
        // Restarting the picture processing resets the picture's shape; set the lens again.
        camera.setFocalLength(camera.getFocalLength());
        backdrop.fitView();
        framing.layout(viewLeft, STATUS_BAR, viewRight - viewLeft, middleHeight - CameraTabs.HEIGHT);
        gettingStarted.place(gui, viewLeft, STATUS_BAR, DOCK_DEPTH);
        plan.place(gui, viewLeft, viewRight, STATUS_BAR, height - TOP_BAR - CameraTabs.HEIGHT, DOCK_DEPTH);
    }

    // Lemur panels hang down from their top-left corner; y counts up from the bottom of the window.
    private void place(Panel panel, float x, float top, float panelWidth, float panelHeight) {
        panel.setPreferredSize(new Vector3f(panelWidth, panelHeight, 0));
        panel.setLocalTranslation(x, top, DOCK_DEPTH);
        if (panel.getParent() == null) {
            gui.attachChild(panel);
        }
    }

    private void placeGrip(DockGrip grip, float x, float top, float gripHeight) {
        place(grip.panel(), x - DockGrip.WIDTH / 2f, top, DockGrip.WIDTH, gripHeight);
        grip.panel().setLocalTranslation(x - DockGrip.WIDTH / 2f, top, GRIP_DEPTH);
    }

    private void resizeLibrary(float x) {
        float room = windowWidth() - 2 * railWidth() - MIN_VIEW - (inspectorOpen ? inspectorWidth : 0f);
        libraryWidth = clampDock(x - railWidth(), LIBRARY, room);
        layoutPending = true;
    }

    private void resizeInspector(float x) {
        float room = windowWidth() - 2 * railWidth() - MIN_VIEW - (libraryOpen ? libraryWidth : 0f);
        inspectorWidth = clampDock(windowWidth() - railWidth() - x, INSPECTOR, room);
        layoutPending = true;
    }

    private static float clampDock(float wanted, float narrowest, float room) {
        return Math.max(narrowest, Math.min(wanted, Math.min(MAX_DOCK, room)));
    }

    private void rememberDockWidths() {
        settings.putInteger(LIBRARY_WIDTH_SETTING, Math.round(libraryWidth));
        settings.putInteger(INSPECTOR_WIDTH_SETTING, Math.round(inspectorWidth));
        SettingsStore.save(settings);
    }

    private Panel[] allPanels() {
        return new Panel[] {topBar, statusBar, rail, library.panel(), inspector.panel(), inspectorRail,
                cameraTabs.panel()};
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
        libraryGrip.panel().removeFromParent();
        inspectorGrip.panel().removeFromParent();
        gettingStarted.place(null, 0, 0, 0);
        plan.place(null, 0, 0, 0, 0, 0);
    }

    // Views besides the engine's own need their pieces placed by hand before drawing.
    @Override
    public void render(RenderManager renderManager) {
        inspector.render();
        library.render();
        popupLayer.render();
    }

    @Override
    protected void cleanup(Application app) {
        stopTray();
        app.getInputManager().removeRawInputListener(viewDragging);
        app.getInputManager().removeRawInputListener(popupKeyGuard);
        app.getInputManager().removeRawInputListener(shortcuts);
        AppLog.setUncaughtListener(ErrorWindow::showUnexpected);
    }
}
