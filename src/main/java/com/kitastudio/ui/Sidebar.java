package com.kitastudio.ui;

import com.jme3.app.Application;
import com.jme3.app.SimpleApplication;
import com.jme3.app.state.BaseAppState;
import com.jme3.math.Vector3f;
import com.kitastudio.camera.StudioCamera;
import com.kitastudio.io.ImageImporter;
import com.kitastudio.io.PngExporter;
import com.kitastudio.lights.Equipment;
import com.kitastudio.lights.Lights;
import com.kitastudio.lights.StudioLight;
import com.kitastudio.scene.Backdrop;
import com.kitastudio.scene.BuiltInModel;
import com.kitastudio.scene.Subject;
import com.simsilica.lemur.Axis;
import com.simsilica.lemur.Button;
import com.simsilica.lemur.Container;
import com.simsilica.lemur.FillMode;
import com.simsilica.lemur.Label;
import com.simsilica.lemur.component.SpringGridLayout;
import com.simsilica.lemur.event.DefaultMouseListener;
import com.simsilica.lemur.event.MouseEventControl;
import com.simsilica.lemur.style.ElementId;
import java.io.File;
import java.io.IOException;
import java.util.List;

/**
 * The studio's sidebar: a full-height panel on the left with three tabs, in the order of the workflow:
 * Props (what is photographed and what is behind it), Lights, and Camera. Export sits in the header,
 * always one click away. The 3D view uses the rest of the window.
 *
 * It only calls the other parts; it never touches engine lights, nodes or materials (AGENTS.md rule 1).
 */
public class Sidebar extends BaseAppState {

    private static final float WIDTH = 360f;

    private enum Tab { PROPS, LIGHTS, CAMERA }

    private final Subject subject;
    private final Lights lights;
    private final StudioCamera camera;
    private final Backdrop backdrop;
    private final PngExporter exporter;

    private FileDialogs fileDialogs;
    private Container root;
    private Container tabBar;
    private Container page;
    private Label status;

    // One page per tab, built once and swapped in and out.
    private Container propsPage;
    private Container lightsPage;
    private Container cameraPage;
    private Tab openTab = Tab.PROPS;

    private Container subjectGrid;
    private Container lightList;
    private Container lockChoice;
    private Label selectedTitle;
    private SliderRow power;
    private SliderRow colour;
    private SliderRow angle;
    private SliderRow height;
    private SliderRow distance;
    private SliderRow focalLength;

    private StudioLight selected;

    public Sidebar(Subject subject, Lights lights, StudioCamera camera, Backdrop backdrop, PngExporter exporter) {
        this.subject = subject;
        this.lights = lights;
        this.camera = camera;
        this.backdrop = backdrop;
        this.exporter = exporter;
    }

    /** The light the sliders and keyboard currently control, or null if there are none. */
    public StudioLight getSelected() {
        return selected;
    }

    @Override
    protected void initialize(Application app) {
        fileDialogs = new FileDialogs(app);
        // The style (fonts, colours, shapes) must exist before the first element is created.
        StudioStyle.apply(app.getAssetManager());

        float screenWidth = app.getCamera().getWidth();
        float screenHeight = app.getCamera().getHeight();

        // Rows keep their natural height (FillMode.None) and stretch to the sidebar's width (FillMode.Even).
        root = new Container(new SpringGridLayout(Axis.Y, Axis.X, FillMode.None, FillMode.Even), StudioStyle.SIDEBAR);
        root.setPreferredSize(new Vector3f(WIDTH, screenHeight, 0));
        root.setLocalTranslation(0, screenHeight, 0);
        // Clicks anywhere on the sidebar stop here, so they never turn the camera behind it.
        MouseEventControl.addListenersToSpatial(root, new DefaultMouseListener());

        addHeader();
        tabBar = root.addChild(new Container(new SpringGridLayout(Axis.X, Axis.Y, FillMode.Even, FillMode.Even),
                StudioStyle.TAB_BAR));
        page = root.addChild(new Container());

        propsPage = buildPropsPage();
        lightsPage = buildLightsPage();
        cameraPage = buildCameraPage();
        openTab(Tab.PROPS);

        selectLight(lights.getAll().isEmpty() ? null : lights.getAll().get(0));
        // The 3D view starts where the sidebar ends.
        camera.setViewArea(WIDTH / screenWidth);
    }

    // Title on the left, the main action (export) on the right, status underneath.
    private void addHeader() {
        Container header = root.addChild(new Container(
                new SpringGridLayout(Axis.X, Axis.Y, FillMode.First, FillMode.None)));
        // In a left-to-right container, each child added goes to the right of the previous one.
        Container titles = header.addChild(new Container());
        titles.addChild(new Label("Kita Studio", StudioStyle.TITLE));
        titles.addChild(new Label("Virtual photo studio", StudioStyle.HINT));
        Button export = header.addChild(new Button("Export PNG", StudioStyle.PRIMARY));
        export.addClickCommands(source -> fileDialogs.savePng(this::exportPng));
        status = root.addChild(new Label("", StudioStyle.HINT));
    }

    private void openTab(Tab tab) {
        openTab = tab;
        tabBar.clearChildren();
        addTab(Tab.PROPS, "Props");
        addTab(Tab.LIGHTS, "Lights");
        addTab(Tab.CAMERA, "Camera");

        page.clearChildren();
        switch (tab) {
            case PROPS -> page.addChild(propsPage);
            case LIGHTS -> page.addChild(lightsPage);
            case CAMERA -> page.addChild(cameraPage);
        }
    }

    private void addTab(Tab tab, String text) {
        ElementId look = tab == openTab ? StudioStyle.ACTIVE_TAB : StudioStyle.TAB;
        Button button = tabBar.addChild(new Button(text, look));
        button.addClickCommands(source -> openTab(tab));
    }

    // ----- Props: subject and backdrop -----

    private Container buildPropsPage() {
        Container props = new Container();

        Container subjectCard = card(props, "Subject");
        subjectCard.addChild(new Label("What you are photographing", StudioStyle.HINT));
        subjectGrid = subjectCard.addChild(new Container(
                new SpringGridLayout(Axis.Y, Axis.X, FillMode.Even, FillMode.Even)));
        showSubjects();

        Container backdropCard = card(props, "Backdrop");
        backdropCard.addChild(new Label("A photo behind the subject, filling the view", StudioStyle.HINT));
        Button choose = backdropCard.addChild(new Button("Choose image\u2026"));
        choose.addClickCommands(source -> fileDialogs.openImage(this::loadBackground));
        return props;
    }

    // Two columns of models; the one in the studio is shown in purple.
    private void showSubjects() {
        subjectGrid.clearChildren();
        for (BuiltInModel model : BuiltInModel.values()) {
            ElementId look = model == subject.getCurrentModel() ? StudioStyle.CHOSEN : StudioStyle.CHOICE;
            int index = model.ordinal();
            Button choose = subjectGrid.addChild(new Button(model.getDisplayName(), look), index / 2, index % 2);
            choose.addClickCommands(source -> {
                subject.show(model);
                showSubjects();
            });
        }
    }

    // ----- Lights: equipment, the lights in the scene, and the selected light's settings -----

    private Container buildLightsPage() {
        Container lightsTab = new Container();

        Container sceneCard = card(lightsTab, "Lights in the scene");
        Container addRow = sceneCard.addChild(new Container(
                new SpringGridLayout(Axis.X, Axis.Y, FillMode.Even, FillMode.Even)));
        for (Equipment equipment : Equipment.values()) {
            Button add = addRow.addChild(new Button("+ " + equipment.getDisplayName()));
            // New lights start front-left of the subject, a common starting point for a key light.
            add.addClickCommands(source -> selectLight(lights.add(equipment, -45f, 3f, 4f, 0f, true)));
        }
        lightList = sceneCard.addChild(new Container());
        Button preset = sceneCard.addChild(new Button("Use three-point lighting"));
        preset.addClickCommands(source -> {
            lights.applyThreePoint();
            selectLight(lights.getAll().get(0));
        });

        Container settingsCard = new Container(StudioStyle.CARD);
        lightsTab.addChild(settingsCard);
        selectedTitle = settingsCard.addChild(new Label("", StudioStyle.CARD_TITLE));
        power = new SliderRow(settingsCard, "Power", "%+.1f st", -4, 4, 0, 0.5);
        colour = new SliderRow(settingsCard, "Colour", "%.0f K", 2000, 10000, Lights.DAYLIGHT_KELVIN, 100);
        angle = new SliderRow(settingsCard, "Angle", "%.0f\u00B0", -180, 180, 0, 5);
        height = new SliderRow(settingsCard, "Height", "%.1f m", Lights.MIN_HEIGHT, Lights.MAX_HEIGHT, 3, 0.1);
        distance = new SliderRow(settingsCard, "Distance", "%.1f m",
                Lights.MIN_DISTANCE, Lights.MAX_DISTANCE, 4, 0.1);
        settingsCard.addChild(new Label("Keys: J L circle \u00B7 I K closer/farther \u00B7 U O height",
                StudioStyle.HINT));
        return lightsTab;
    }

    private void selectLight(StudioLight light) {
        selected = light;
        showLightList();
        if (light == null) {
            selectedTitle.setText("No light selected");
            return;
        }
        int number = lights.getAll().indexOf(light) + 1;
        selectedTitle.setText("Light " + number + " \u00B7 " + light.getEquipment().getDisplayName());
        power.show(light.getStops());
        colour.show(light.getKelvin());
        showPlacement();
    }

    // One row per light: its name (purple when selected, click to select) and a Remove button.
    private void showLightList() {
        lightList.clearChildren();
        List<StudioLight> all = lights.getAll();
        for (int i = 0; i < all.size(); i++) {
            StudioLight light = all.get(i);
            Container row = lightList.addChild(new Container(
                    new SpringGridLayout(Axis.X, Axis.Y, FillMode.First, FillMode.Even)));
            ElementId look = light == selected ? StudioStyle.CHOSEN : StudioStyle.CHOICE;
            Button choose = row.addChild(new Button((i + 1) + "  " + light.getEquipment().getDisplayName(), look));
            choose.addClickCommands(source -> selectLight(light));
            Button remove = row.addChild(new Button("Remove", StudioStyle.QUIET));
            remove.addClickCommands(source -> removeLight(light));
        }
    }

    private void removeLight(StudioLight light) {
        lights.remove(light);
        if (light == selected) {
            selectLight(lights.getAll().isEmpty() ? null : lights.getAll().get(0));
        } else {
            showLightList();
        }
    }

    private void showPlacement() {
        angle.show(selected.getAngle());
        height.show(selected.getHeight());
        distance.show(selected.getDistance());
    }

    // ----- Camera: lens and tripod lock -----

    private Container buildCameraPage() {
        Container cameraTab = new Container();

        Container lensCard = card(cameraTab, "Lens");
        focalLength = new SliderRow(lensCard, "Focal", "%.0f mm",
                StudioCamera.MIN_FOCAL_LENGTH, StudioCamera.MAX_FOCAL_LENGTH, camera.getFocalLength(), 5);
        lensCard.addChild(new Label("Short is a wide view, long is a close-up", StudioStyle.HINT));

        Container tripodCard = card(cameraTab, "Tripod");
        lockChoice = tripodCard.addChild(new Container(
                new SpringGridLayout(Axis.X, Axis.Y, FillMode.Even, FillMode.Even)));
        showLockChoice();
        tripodCard.addChild(new Label("Move: W A S D, Q Z up and down", StudioStyle.HINT));
        tripodCard.addChild(new Label("Look: arrow keys, or drag in the view", StudioStyle.HINT));
        return cameraTab;
    }

    // Two-way switch: "Free" or "Locked", the current one in purple.
    private void showLockChoice() {
        lockChoice.clearChildren();
        addLockOption("Free to move", false);
        addLockOption("Locked", true);
    }

    private void addLockOption(String text, boolean lock) {
        ElementId look = camera.isLocked() == lock ? StudioStyle.CHOSEN : StudioStyle.CHOICE;
        Button option = lockChoice.addChild(new Button(text, look));
        option.addClickCommands(source -> {
            camera.setLocked(lock);
            showLockChoice();
        });
    }

    // ----- Every frame: read the sliders -----

    @Override
    public void update(float tpf) {
        if (selected != null) {
            if (power.changed()) {
                lights.setPower(selected, power.value());
            }
            if (colour.changed()) {
                lights.setKelvin(selected, colour.value());
            }
            // Single | on purpose: every slider is checked, so none keeps an unread change for later.
            if (angle.changed() | height.changed() | distance.changed()) {
                lights.setPlacement(selected, angle.value(), height.value(), distance.value());
            }
            // The keyboard can move the light too; keep the sliders showing where it really is.
            showPlacement();
        }
        if (focalLength.changed()) {
            camera.setFocalLength(focalLength.value());
        }
    }

    // ----- Helpers -----

    // A white card with a title, added to the given page.
    private static Container card(Container parent, String title) {
        Container card = parent.addChild(new Container(StudioStyle.CARD));
        card.addChild(new Label(title, StudioStyle.CARD_TITLE));
        return card;
    }

    // Runs on the engine thread (FileDialogs hands the file back with enqueue).
    private void loadBackground(File file) {
        try {
            backdrop.show(ImageImporter.load(file));
            status.setText("Backdrop: " + file.getName());
        } catch (IOException e) {
            status.setText("Could not open: " + e.getMessage());
        }
    }

    // Runs on the engine thread; the exporter reports back from its writer thread,
    // so the message is handed to the engine thread before touching the label.
    private void exportPng(File file) {
        status.setText("Exporting\u2026");
        exporter.export(file, message -> getApplication().enqueue(() -> status.setText(message)));
    }

    @Override
    protected void onEnable() {
        ((SimpleApplication) getApplication()).getGuiNode().attachChild(root);
    }

    @Override
    protected void onDisable() {
        root.removeFromParent();
    }

    @Override
    protected void cleanup(Application app) {
        // Nothing to release; the sidebar is detached in onDisable.
    }
}
