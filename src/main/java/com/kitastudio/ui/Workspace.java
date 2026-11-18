package com.kitastudio.ui;

import com.jme3.app.Application;
import com.jme3.app.SimpleApplication;
import com.jme3.app.state.BaseAppState;
import com.jme3.math.Ray;
import com.jme3.math.Vector3f;
import com.jme3.renderer.RenderManager;
import com.jme3.scene.Node;
import com.jme3.system.AppSettings;
import com.kitastudio.camera.AspectRatio;
import com.kitastudio.camera.CompositionGuide;
import com.kitastudio.camera.PostProcessing;
import com.kitastudio.camera.Quality;
import com.kitastudio.camera.SavedView;
import com.kitastudio.camera.SavedViews;
import com.kitastudio.camera.StudioCamera;
import com.kitastudio.io.ExportOptions;
import com.kitastudio.io.PhotoExporter;
import com.kitastudio.io.PictureFormat;
import com.kitastudio.io.SceneData;
import com.kitastudio.io.SceneJson;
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
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.function.Consumer;

/** The studio's interface: top bar, library and inspector docks, status bar and the 3D view (AGENTS.md rule 1). */
public class Workspace extends BaseAppState {

    // Taller than its buttons: the extra room shows below them, separating the bar from the docks.
    private static final float TOP_BAR = 60f;
    private static final float TOP_BAR_GAP = 14f;
    private static final float STATUS_BAR = 28f;
    private static final float RAIL = 56f;
    private static final float LIBRARY = 300f;
    private static final float INSPECTOR = 330f;
    // Docks sit in front of the framing aids.
    private static final float DOCK_DEPTH = 10f;
    private static final float[] WHOLE_PICTURE = {0, 0, 1, 1};
    // The name the orbit choice is stored under with the window settings, so it is kept between runs.
    private static final String ORBIT_SETTING = "KitaOrbitSelected";
    // Undo waits this long after the last click, key or scroll, so one slider drag or typed word is one step.
    private static final float HISTORY_PAUSE = 0.4f;
    // Undo snapshots leave the camera's position out (looking around is not an edit), so it is fixed here.
    private static final float[] SNAPSHOT_POSITION = {0, 0, 0};
    private static final float[] SNAPSHOT_ROTATION = {0, 0, 0, 1};

    final Props props;
    final Lights lights;
    final StudioCamera camera;
    final PostProcessing post;
    final Backdrop backdrop;
    final Floor floor;
    final StageSet stageSet;
    final SavedViews views = new SavedViews();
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
    private MoveGizmo gizmo;
    // Reused every frame for the gizmo (AGENTS.md rule 3).
    private final Vector3f gizmoCentre = new Vector3f();
    private LibraryDock library;
    private InspectorDock inspector;
    private Container aspectSlot;
    private FramingMenu framingMenu;
    private GuideMenu guideMenu;
    private Container guideSlot;
    // The guide G brings back after hiding it; thirds until the user picks another.
    private CompositionGuide lastGuide = CompositionGuide.THIRDS;
    private Container markerSlot;
    private boolean libraryOpen = true;
    private boolean inspectorOpen = true;
    private int lastWidth;
    private int lastHeight;
    // The export's longest side in pixels, or 0 for the size of the view on screen (see ExportDialog.SIZES).
    private int exportSize;
    private ExportOptions exportOptions = new ExportOptions(PictureFormat.PNG, 0.9f);
    private boolean includeShotDetails = true;
    // True from asking for a picture until the studio is back to normal; a batch keeps it set throughout.
    private boolean takingPicture;
    private ExportDialog exportDialog;

    // The scene file being worked on, or null for a new scene that was never saved.
    private File sceneFile;
    // A scene to open as soon as the studio is ready (chosen in the launch window), or null.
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
    // Seconds until undo records the latest change; negative when nothing is waiting.
    private float historyCountdown = -1f;
    private HelpMenu helpMenu;
    private PopupLayer popupLayer;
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

    /** True while the mouse moves something in the 3D view or looks around; shortcuts wait until it ends. */
    boolean isDraggingInView() {
        return viewDragging.isActive();
    }

    @Override
    protected void initialize(Application app) {
        files = new FileDialogs(app);
        gui = ((SimpleApplication) app).getGuiNode();
        // The style (fonts, colours, shapes) must exist before the first element is created.
        StudioStyle.apply(app.getAssetManager());

        framing = new FramingOverlay(gui);
        gizmo = new MoveGizmo(gui, app.getAssetManager(), camera);
        buildTopBar();
        buildStatusBar();
        library = new LibraryDock(this);
        rail = library.buildRail();
        inspector = new InspectorDock(this);
        inspectorRail = inspector.buildRail();
        // After the inspector's scrolling page, so menus and windows draw above it.
        popupLayer = new PopupLayer(app);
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

        applyQuality(quality);
        select(props.getAll().isEmpty() ? null : props.getAll().get(0));
        if (startScene != null) {
            openScene(startScene);
            startScene = null;
        } else {
            setFraming(startAspect, null, 0);
            history.reset(snapshot());
        }
    }

    private void buildTopBar() {
        // Controls fill the bar's inner height, so with centred text they all share one middle line.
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
        open.addClickCommands(source -> openSceneFile());
        Button save = topBar.addChild(Widgets.iconButton(Icon.SAVE));
        save.addClickCommands(source -> saveScene());
        Button undo = topBar.addChild(Widgets.iconButton(Icon.UNDO));
        undo.addClickCommands(source -> undo());
        Button redo = topBar.addChild(Widgets.iconButton(Icon.REDO));
        redo.addClickCommands(source -> redo());

        gap();
        Label frame = topBar.addChild(new Label("Frame", StudioStyle.HINT));
        frame.setIcon(Icons.component(Icon.CROP, StudioStyle.MUTED));
        frame.setInsets(new Insets3f(0, 0, 0, 8));
        // The shape button lives in its own slot, so it can be rebuilt with the new shape's name in place.
        framingMenu = new FramingMenu(this);
        aspectSlot = topBar.addChild(new Container());
        showAspectChoice();

        // Own slots, so each toggle can be swapped in place for its other look.
        gap();
        guideMenu = new GuideMenu(this);
        guideSlot = topBar.addChild(new Container());
        showGuideChoice();
        markerSlot = topBar.addChild(new Container());
        showMarkerToggle();

        gap();
        // Export opens a window with the format, size and other options.
        exportDialog = new ExportDialog(this);
        Button export = topBar.addChild(Widgets.button(Icon.DOWNLOAD, "Export", StudioStyle.PRIMARY));
        export.addClickCommands(source -> exportPhoto());

        // Help sits at the far right, as in most programs: controls, bug report, credits, version.
        helpMenu = new HelpMenu(this);
        gap();
        Button help = topBar.addChild(Widgets.iconButton(Icon.HELP));
        help.addClickCommands(source -> helpMenu.open(help));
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

    // The guide's name while one is shown, "Guides" otherwise; it opens the guide menu.
    private void showGuideChoice() {
        guideSlot.clearChildren();
        CompositionGuide guide = framing.getGuide();
        Button choice = guideSlot.addChild(Widgets.button(Icon.GRID,
                guide == null ? "Guides" : guide.getDisplayName(),
                guide == null ? StudioStyle.CHOICE : StudioStyle.CHOSEN));
        choice.addClickCommands(source -> guideMenu.open(choice));
    }

    // Hiding the light shapes only tidies the view; the lights still shine, and exports never include them.
    private void showMarkerToggle() {
        markerSlot.clearChildren();
        boolean shown = lights.areMarkersVisible();
        Button toggle = markerSlot.addChild(Widgets.button(shown ? Icon.EYE : Icon.EYE_OFF, "Lights",
                shown ? StudioStyle.CHOSEN : StudioStyle.CHOICE));
        toggle.addClickCommands(source -> toggleLightShapes());
    }

    /** Shows or hides the composition guide (G): hiding remembers it, so the same one comes back. */
    void toggleGuide() {
        setGuide(framing.getGuide() == null ? lastGuide : null);
    }

    /** Shows {@code guide}, or none for null. */
    void setGuide(CompositionGuide guide) {
        if (guide != null) {
            lastGuide = guide;
        }
        framing.setGuide(guide, framing.getTurn());
        showGuideChoice();
        layout();
    }

    /** Points a spiral or the golden triangles to the next corner. */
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
    }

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

    void saveScene() {
        if (sceneFile == null) {
            files.saveScene(this::saveSceneAs);
        } else {
            saveSceneAs(sceneFile);
        }
    }

    void saveSceneAs() {
        files.saveScene(this::saveSceneAs);
    }

    void openSceneFile() {
        files.openScene(this::openScene);
    }

    /** Opens the export window (Export button and Ctrl+E). */
    void exportPhoto() {
        if (!busy()) {
            exportDialog.open();
        }
    }

    /** Asks for a file name, then exports the picture with the chosen options. */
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
            takePicture((crop, onCaptured) -> exporter.export(file, exportOptions, shotDetailsText(), crop,
                            onCaptured, outcome -> getApplication().enqueue(() -> status(outcome.message()))),
                    () -> takingPicture = false);
        });
    }

    /** Copies the picture, at the export size, to the system clipboard. */
    void copyPicture() {
        if (busy()) {
            return;
        }
        takingPicture = true;
        status("Copying\u2026");
        takePicture((crop, onCaptured) -> exporter.copyToClipboard(crop, onCaptured,
                        outcome -> getApplication().enqueue(() -> status(outcome.message()))),
                () -> takingPicture = false);
    }

    /** Exports one picture per saved view, each named after its view, then puts the camera back. */
    void exportSavedViews() {
        if (busy()) {
            return;
        }
        // A copy, so removing a view while the batch runs changes nothing.
        List<SavedView> all = List.copyOf(views.getAll());
        if (all.isEmpty()) {
            status("No saved views yet: save one on the Camera tab first.");
            return;
        }
        files.savePhoto("Export saved views (each file gets the view's name)", exportOptions.format(), base -> {
            if (!busy()) {
                exportViews(all, base);
            }
        });
    }

    // Runs on the engine thread. {@code taken}, {@code finished} and {@code failures} are only touched there too,
    // because outcomes come back through enqueue.
    private void exportViews(List<SavedView> all, File base) {
        takingPicture = true;
        SavedView start = new SavedView("", camera.getPosition(), camera.getRotation(), camera.getFocalLength(),
                aspect());
        Set<String> taken = new HashSet<>();
        int[] finished = {0};
        List<String> failures = new ArrayList<>();
        exportView(all, 0, base, start, taken, outcome -> {
            finished[0]++;
            if (!outcome.done()) {
                failures.add(outcome.message());
            }
            if (finished[0] == all.size()) {
                int n = all.size();
                status(failures.isEmpty() ? "Exported " + n + " views to " + base.getParentFile().getName()
                        : "Exported " + (n - failures.size()) + " of " + n + " views. " + failures.get(0));
            }
        });
    }

    // One view at a time: the next is asked for only once the previous frame is captured, because the
    // exporter holds a single request.
    private void exportView(List<SavedView> all, int index, File base, SavedView start, Set<String> taken,
                            Consumer<PhotoExporter.Outcome> tally) {
        if (index == all.size()) {
            views.moveCamera(start, camera);
            setAspect(start.getAspect());
            inspector.refresh();
            takingPicture = false;
            return;
        }
        SavedView view = all.get(index);
        views.moveCamera(view, camera);
        // Also lays the view out again, so the crop below is the view's own.
        setAspect(view.getAspect());
        status("Exporting view " + (index + 1) + " of " + all.size() + "\u2026");
        File file = exportOptions.format().fileForView(base, view.getName(), taken);
        takePicture((crop, onCaptured) -> exporter.export(file, exportOptions, shotDetailsText(), crop, onCaptured,
                        outcome -> getApplication().enqueue(() -> tally.accept(outcome))),
                () -> exportView(all, index + 1, base, start, taken, tally));
    }

    // Exports and copies change the quality and view for a frame; anything else that takes a picture or moves
    // the camera waits until they are done.
    private boolean busy() {
        if (takingPicture) {
            status("Wait until the export has finished.");
        }
        return takingPicture;
    }

    // Built when the picture is asked for, so each saved view in a batch gets its own lens.
    private String shotDetailsText() {
        return includeShotDetails ? ShotDetails.describe(camera, post, lights.getAll(), aspect()) : null;
    }

    // Runs on the engine thread; the package is written on another thread so a big scene does not freeze the studio.
    private void saveSceneAs(File file) {
        // The preview capture would replace an export's request, which then never finishes.
        if (busy()) {
            return;
        }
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
        history.reset(snapshot());
        historyCountdown = -1f;
        return problems;
    }

    private void setSceneFile(File file) {
        sceneFile = file;
        String name = file == null ? "Untitled" : file.getName().replace(SceneFile.EXTENSION, "");
        title.setText("Kita Studio  \u00B7  " + name);
    }

    void status(String message) {
        status.setText(message);
        noteActivity();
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
        noteActivity();
    }

    /** Removes the selected object or light from the scene. */
    void removeSelected() {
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

    /** Called after any click, key or scroll; undo records a step once the user pauses. */
    void noteActivity() {
        historyCountdown = HISTORY_PAUSE;
    }

    void undo() {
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
        history.record(snapshot());
    }

    // The scene as undo remembers it: everything a saved scene has, except where the camera stands.
    private String snapshot() {
        SceneData scene = SceneSession.capture(this);
        scene.position = SNAPSHOT_POSITION;
        scene.rotation = SNAPSHOT_ROTATION;
        return SceneJson.snapshot(scene);
    }

    private void restore(String state, String done) {
        // Selection is kept by position in the list, because restoring may replace the objects themselves.
        int propIndex = selected instanceof Prop prop ? props.getAll().indexOf(prop) : -1;
        int lightIndex = selected instanceof StudioLight light ? lights.getAll().indexOf(light) : -1;
        List<String> problems;
        try {
            problems = SceneSession.restore(this, SceneJson.fromSnapshot(state));
        } catch (IOException e) {
            status("Could not undo: " + e.getMessage());
            return;
        }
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

    /** Jumps to saved view {@code index} (0 for the first), if there is one. */
    void goToView(int index) {
        if (index < views.getAll().size()) {
            goToView(views.getAll().get(index));
        }
    }

    AspectRatio aspect() {
        return framing.getAspect();
    }

    /** The composition guide shown, or null for none. */
    CompositionGuide guide() {
        return framing.getGuide();
    }

    /** 0 to 3: which corner the guide is turned to. */
    int guideTurn() {
        return framing.getTurn();
    }

    /** Sets the crop and guide, for example from a saved scene, and updates their buttons. */
    void setFraming(AspectRatio aspect, CompositionGuide guide, int turn) {
        framing.setAspect(aspect);
        framing.setGuide(guide, turn);
        if (guide != null) {
            lastGuide = guide;
        }
        showAspectChoice();
        showGuideChoice();
    }

    /** Picks the crop shape from the framing menu. */
    void setAspect(AspectRatio aspect) {
        framing.setAspect(aspect);
        showAspectChoice();
        layout();
    }

    /** Remembers the camera, lens and crop as they are now, under {@code name} (blank: "View N"). */
    void saveView(String name) {
        SavedView view = views.save(name, camera, aspect());
        status("Saved view \u201C" + view.getName() + "\u201D");
    }

    /** Jumps back to a saved view; works with the tripod locked too, since the user asked for it. */
    void goToView(SavedView view) {
        if (busy()) {
            return;
        }
        views.moveCamera(view, camera);
        setAspect(view.getAspect());
        inspector.refresh();
        status("View \u201C" + view.getName() + "\u201D");
    }

    /**
     * Sets the focus distance to the selected object, as a photographer focuses on the subject: on the surface
     * the camera sees (the face of a bust), not the middle of the object behind it.
     */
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

    /** Whether right-drag circles the selected object (and the wheel moves closer) instead of looking around. */
    boolean isOrbitOn() {
        return settings.getBoolean(ORBIT_SETTING);
    }

    /** Turns orbiting on or off and remembers the choice for next time. */
    void setOrbitOn(boolean on) {
        settings.putBoolean(ORBIT_SETTING, on);
        SettingsStore.save(settings);
    }

    /** With orbiting on and an object selected, writes the object's middle into {@code store}; false otherwise. */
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
                && shareY >= view.getViewPortBottom() && shareY <= view.getViewPortTop();
    }

    /** The move gizmo's arrows on the selected object. */
    MoveGizmo gizmo() {
        return gizmo;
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

    // Shadow detail goes to the lights; edge smoothing and blur samples to the picture processing (AGENTS.md rule 5).
    private void applyQuality(Quality q) {
        lights.setShadowDetail(q.getShadowMapSize(), q.hasSmoothShadowEdges());
        post.setAntiAliasing(q.hasAntiAliasing());
        post.setBlurSamples(q.getBlurSamples());
    }

    /** How {@link #takePicture} asks the exporter for the frame: with the crop to keep and the capture callback. */
    private interface Shot {
        void request(float[] crop, Runnable onCaptured);
    }

    // Runs on the engine thread. The captured frame uses High quality (AGENTS.md rule 5), then the studio switches
    // back; {@code then} runs on the engine thread once the studio is back to normal.
    private void takePicture(Shot shot, Runnable then) {
        Quality preview = quality;
        applyQuality(Quality.HIGH);
        // The light markers help in the studio but do not belong in the photo.
        lights.setMarkersShown(false);
        if (exportSize == 0) {
            shot.request(framing.getCrop(), () -> getApplication().enqueue(() -> {
                applyQuality(preview);
                lights.setMarkersShown(true);
                then.run();
            }));
            return;
        }

        // Bigger than the screen: for one frame the 3D view draws into an off-screen picture of the export size.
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
        shot.request(WHOLE_PICTURE, () -> getApplication().enqueue(() -> {
            layout(() -> {
                exporter.renderToScreen();
                camera.endExportFrame();
            });
            applyQuality(preview);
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
        // The window can be resized at any time; rearrange the docks when it is.
        int width = windowWidth();
        int height = windowHeight();
        if (width != lastWidth || height != lastHeight) {
            lastWidth = width;
            lastHeight = height;
            layout();
        }
        // The move gizmo follows the selected object, and the camera, every frame.
        gizmo.update(selected instanceof Prop prop ? props.centreOf(prop, gizmoCentre) : null);
        inspector.update(tpf);
        library.update();
        exportDialog.update();
        popupLayer.update(tpf);
        if (historyCountdown >= 0f) {
            historyCountdown -= tpf;
            if (historyCountdown < 0f) {
                recordHistory();
            }
        }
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

    // Views besides the engine's own need their pieces placed by hand before drawing.
    @Override
    public void render(RenderManager renderManager) {
        inspector.render();
        popupLayer.render();
    }

    @Override
    protected void cleanup(Application app) {
        app.getInputManager().removeRawInputListener(viewDragging);
        app.getInputManager().removeRawInputListener(popupKeyGuard);
        app.getInputManager().removeRawInputListener(shortcuts);
    }
}
