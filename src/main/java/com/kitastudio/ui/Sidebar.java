package com.kitastudio.ui;

import com.jme3.app.Application;
import com.jme3.app.SimpleApplication;
import com.jme3.app.state.BaseAppState;
import com.jme3.math.Vector3f;
import com.jme3.scene.Node;
import com.kitastudio.camera.StudioCamera;
import com.kitastudio.io.ImageImporter;
import com.kitastudio.io.PngExporter;
import com.kitastudio.lights.Equipment;
import com.kitastudio.lights.Lights;
import com.kitastudio.lights.StudioLight;
import com.kitastudio.scene.Backdrop;
import com.kitastudio.scene.BackdropImage;
import com.kitastudio.scene.BuiltInModel;
import com.kitastudio.scene.Prop;
import com.kitastudio.scene.Props;
import com.simsilica.lemur.Axis;
import com.simsilica.lemur.Button;
import com.simsilica.lemur.Container;
import com.simsilica.lemur.FillMode;
import com.simsilica.lemur.Label;
import com.simsilica.lemur.Panel;
import com.simsilica.lemur.component.SpringGridLayout;
import com.simsilica.lemur.event.DefaultMouseListener;
import com.simsilica.lemur.event.MouseEventControl;
import com.simsilica.lemur.style.ElementId;
import java.io.File;
import java.io.IOException;
import java.util.List;

/**
 * The studio's sidebar: a full-height panel on the left with four tabs, in the order of the workflow:
 * Objects (what is photographed), Backdrop (what is behind it), Lights and Camera. Export sits in the
 * header, always one click away. The sidebar can fold into a slim rail to give the 3D view more room.
 *
 * It only calls the other parts; it never touches engine lights, nodes or materials (AGENTS.md rule 1).
 */
public class Sidebar extends BaseAppState {

    private static final float WIDTH = 360f;
    private static final float RAIL_WIDTH = 52f;

    private enum Tab { OBJECTS, BACKDROP, LIGHTS, CAMERA }

    private final Props props;
    private final Lights lights;
    private final StudioCamera camera;
    private final Backdrop backdrop;
    private final PngExporter exporter;

    private FileDialogs fileDialogs;
    private float screenWidth;
    private Container root;
    private Container rail;
    private boolean collapsed;
    private Container tabBar;
    private Container page;
    private Label status;

    // One page per tab, built once and swapped in and out.
    private Container objectsPage;
    private Container backdropPage;
    private Container lightsPage;
    private Container cameraPage;
    private Tab openTab = Tab.OBJECTS;

    private ScrollingList propList;
    private Label propTitle;
    private SliderRow propX;
    private SliderRow propZ;
    private SliderRow propTurn;
    private SliderRow propSize;
    private Prop selectedProp;

    private ScrollingList backdropList;

    private ScrollingList lightList;
    private Label lightTitle;
    private SliderRow power;
    private SliderRow colour;
    private SliderRow angle;
    private SliderRow height;
    private SliderRow distance;
    private StudioLight selectedLight;

    private Container lockChoice;
    private SliderRow focalLength;

    public Sidebar(Props props, Lights lights, StudioCamera camera, Backdrop backdrop, PngExporter exporter) {
        this.props = props;
        this.lights = lights;
        this.camera = camera;
        this.backdrop = backdrop;
        this.exporter = exporter;
    }

    /** The light the sliders and keyboard currently control, or null if there are none. */
    public StudioLight getSelected() {
        return selectedLight;
    }

    @Override
    protected void initialize(Application app) {
        fileDialogs = new FileDialogs(app);
        // The style (fonts, colours, shapes) must exist before the first element is created.
        StudioStyle.apply(app.getAssetManager());
        screenWidth = app.getCamera().getWidth();
        float screenHeight = app.getCamera().getHeight();

        root = fullHeightPanel(WIDTH, screenHeight);
        addHeader();
        tabBar = root.addChild(new Container(new SpringGridLayout(Axis.X, Axis.Y, FillMode.Even, FillMode.Even),
                StudioStyle.TAB_BAR));
        page = root.addChild(new Container());

        objectsPage = buildObjectsPage();
        backdropPage = buildBackdropPage();
        lightsPage = buildLightsPage();
        cameraPage = buildCameraPage();
        openTab(Tab.OBJECTS);

        rail = fullHeightPanel(RAIL_WIDTH, screenHeight);
        Button expand = rail.addChild(new Button("\u00BB", StudioStyle.QUIET));
        expand.addClickCommands(source -> setCollapsed(false));

        selectProp(props.getAll().isEmpty() ? null : props.getAll().get(0));
        selectLight(lights.getAll().isEmpty() ? null : lights.getAll().get(0));
        showBackdrops();
        // The 3D view starts where the sidebar ends.
        camera.setViewArea(WIDTH / screenWidth);
    }

    // A panel the height of the window, standing at the left edge.
    private static Container fullHeightPanel(float width, float screenHeight) {
        // Rows keep their natural height (FillMode.None) and stretch to the panel's width (FillMode.Even).
        Container panel = new Container(new SpringGridLayout(Axis.Y, Axis.X, FillMode.None, FillMode.Even),
                StudioStyle.SIDEBAR);
        panel.setPreferredSize(new Vector3f(width, screenHeight, 0));
        panel.setLocalTranslation(0, screenHeight, 0);
        // Clicks anywhere on the panel stop here, so they never turn the camera behind it.
        MouseEventControl.addListenersToSpatial(panel, new DefaultMouseListener());
        return panel;
    }

    // Title on the left; export and the fold-away button on the right; status underneath.
    private void addHeader() {
        Container header = root.addChild(new Container(
                new SpringGridLayout(Axis.X, Axis.Y, FillMode.First, FillMode.None)));
        // In a left-to-right container, each child added goes to the right of the previous one.
        Container titles = header.addChild(new Container());
        titles.addChild(new Label("Kita Studio", StudioStyle.TITLE));
        titles.addChild(new Label("Virtual photo studio", StudioStyle.HINT));
        Button export = header.addChild(new Button("Export PNG", StudioStyle.PRIMARY));
        export.addClickCommands(source -> fileDialogs.savePng(this::exportPng));
        Button collapse = header.addChild(new Button("\u00AB", StudioStyle.QUIET));
        collapse.addClickCommands(source -> setCollapsed(true));
        status = root.addChild(new Label("", StudioStyle.HINT));
    }

    // Folds the sidebar into a slim rail, or opens it again; the 3D view takes whatever room is left.
    private void setCollapsed(boolean fold) {
        collapsed = fold;
        if (isEnabled()) {
            showPanel();
        }
        camera.setViewArea((fold ? RAIL_WIDTH : WIDTH) / screenWidth);
        backdrop.fitView();
    }

    private void showPanel() {
        Node gui = ((SimpleApplication) getApplication()).getGuiNode();
        root.removeFromParent();
        rail.removeFromParent();
        gui.attachChild(collapsed ? rail : root);
    }

    private void openTab(Tab tab) {
        openTab = tab;
        tabBar.clearChildren();
        addTab(Tab.OBJECTS, "Objects");
        addTab(Tab.BACKDROP, "Backdrop");
        addTab(Tab.LIGHTS, "Lights");
        addTab(Tab.CAMERA, "Camera");

        page.clearChildren();
        switch (tab) {
            case OBJECTS -> page.addChild(objectsPage);
            case BACKDROP -> page.addChild(backdropPage);
            case LIGHTS -> page.addChild(lightsPage);
            case CAMERA -> page.addChild(cameraPage);
        }
    }

    private void addTab(Tab tab, String text) {
        ElementId look = tab == openTab ? StudioStyle.ACTIVE_TAB : StudioStyle.TAB;
        Button button = tabBar.addChild(new Button(text, look));
        button.addClickCommands(source -> openTab(tab));
    }

    // ----- Objects: add from the shelf or a file, pick one, place it -----

    private Container buildObjectsPage() {
        Container objects = new Container();

        Container addCard = card(objects, "Add an object");
        addCard.addChild(new Label("Built-in models, or your own glTF or OBJ file", StudioStyle.HINT));
        Container shelf = addCard.addChild(new Container(
                new SpringGridLayout(Axis.Y, Axis.X, FillMode.Even, FillMode.Even)));
        for (BuiltInModel model : BuiltInModel.values()) {
            int index = model.ordinal();
            Button add = shelf.addChild(new Button("+ " + model.getDisplayName()), index / 2, index % 2);
            add.addClickCommands(source -> propAdded(props.add(model)));
        }
        Button importModel = addCard.addChild(new Button("Import 3D model\u2026"));
        importModel.addClickCommands(source -> fileDialogs.openModel(this::importModel));

        Container shotCard = card(objects, "In the shot");
        propList = new ScrollingList(shotCard, 3);

        Container placeCard = objects.addChild(new Container(StudioStyle.CARD));
        propTitle = placeCard.addChild(new Label("", StudioStyle.CARD_TITLE));
        propX = new SliderRow(placeCard, "Left/right", "%+.1f m", -Props.MAX_OFFSET, Props.MAX_OFFSET, 0, 0.1);
        propZ = new SliderRow(placeCard, "Front/back", "%+.1f m", -Props.MAX_OFFSET, Props.MAX_OFFSET, 0, 0.1);
        propTurn = new SliderRow(placeCard, "Turn", "%.0f\u00B0", -180, 180, 0, 5);
        propSize = new SliderRow(placeCard, "Size", "%.1f m", Props.MIN_SIZE, Props.MAX_SIZE,
                Props.DEFAULT_SIZE, 0.1);
        return objects;
    }

    private void propAdded(Prop prop) {
        selectProp(prop);
        propList.scrollTo(props.getAll().indexOf(prop));
    }

    private void selectProp(Prop prop) {
        selectedProp = prop;
        showProps();
        if (prop == null) {
            propTitle.setText("No object selected");
            return;
        }
        propTitle.setText(prop.getName());
        propX.show(prop.getX());
        propZ.show(prop.getZ());
        propTurn.show(prop.getTurn());
        propSize.show(prop.getSize());
    }

    // One row per object: its name (purple when selected, click to select) and a Remove button.
    private void showProps() {
        List<Prop> all = props.getAll();
        if (all.isEmpty()) {
            propList.show(1, index -> new Label("Nothing in the shot yet", StudioStyle.HINT));
            return;
        }
        propList.show(all.size(), index -> {
            Prop prop = all.get(index);
            return listRow(prop.getName(), prop == selectedProp, () -> selectProp(prop), () -> removeProp(prop));
        });
    }

    private void removeProp(Prop prop) {
        props.remove(prop);
        if (prop == selectedProp) {
            selectProp(props.getAll().isEmpty() ? null : props.getAll().get(0));
        } else {
            showProps();
        }
    }

    // Runs on the engine thread (FileDialogs hands the file back with enqueue).
    private void importModel(File file) {
        try {
            propAdded(props.importFile(file));
            status.setText("Imported " + file.getName());
        } catch (IOException e) {
            status.setText(e.getMessage());
        }
    }

    // ----- Backdrop: imported pictures, one shown at a time -----

    private Container buildBackdropPage() {
        Container backdropTab = new Container();
        Container backdropCard = card(backdropTab, "Backdrop");
        backdropCard.addChild(new Label("A picture behind the objects, filling the view", StudioStyle.HINT));
        backdropList = new ScrollingList(backdropCard, 4);
        Button importImage = backdropCard.addChild(new Button("Import image\u2026"));
        importImage.addClickCommands(source -> fileDialogs.openImage(this::importBackdrop));
        return backdropTab;
    }

    // "None" first, then every imported picture; the one showing is purple.
    private void showBackdrops() {
        List<BackdropImage> all = backdrop.getAll();
        backdropList.show(all.size() + 1, index -> {
            if (index == 0) {
                Button none = new Button("None (studio black)",
                        backdrop.getCurrent() == null ? StudioStyle.CHOSEN : StudioStyle.CHOICE);
                none.addClickCommands(source -> showBackdrop(null));
                return none;
            }
            BackdropImage image = all.get(index - 1);
            return listRow(image.getName(), image == backdrop.getCurrent(),
                    () -> showBackdrop(image), () -> removeBackdrop(image));
        });
    }

    private void showBackdrop(BackdropImage image) {
        backdrop.show(image);
        showBackdrops();
    }

    private void removeBackdrop(BackdropImage image) {
        backdrop.remove(image);
        showBackdrops();
    }

    // Runs on the engine thread (FileDialogs hands the file back with enqueue).
    private void importBackdrop(File file) {
        try {
            backdrop.add(file.getName(), ImageImporter.load(file));
            showBackdrops();
            backdropList.scrollTo(backdrop.getAll().size());
            status.setText("Backdrop: " + file.getName());
        } catch (IOException e) {
            status.setText("Could not open: " + e.getMessage());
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
            add.addClickCommands(source -> lightAdded(lights.add(equipment, -45f, 3f, 4f, 0f, true)));
        }
        lightList = new ScrollingList(sceneCard, 3);
        Button preset = sceneCard.addChild(new Button("Use three-point lighting"));
        preset.addClickCommands(source -> {
            lights.applyThreePoint();
            selectLight(lights.getAll().get(0));
        });

        Container settingsCard = lightsTab.addChild(new Container(StudioStyle.CARD));
        lightTitle = settingsCard.addChild(new Label("", StudioStyle.CARD_TITLE));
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

    private void lightAdded(StudioLight light) {
        selectLight(light);
        lightList.scrollTo(lights.getAll().indexOf(light));
    }

    private void selectLight(StudioLight light) {
        selectedLight = light;
        showLights();
        if (light == null) {
            lightTitle.setText("No light selected");
            return;
        }
        int number = lights.getAll().indexOf(light) + 1;
        lightTitle.setText("Light " + number + " \u00B7 " + light.getEquipment().getDisplayName());
        power.show(light.getStops());
        colour.show(light.getKelvin());
        showLightPlacement();
    }

    private void showLights() {
        List<StudioLight> all = lights.getAll();
        if (all.isEmpty()) {
            lightList.show(1, index -> new Label("No lights yet", StudioStyle.HINT));
            return;
        }
        lightList.show(all.size(), index -> {
            StudioLight light = all.get(index);
            String name = (index + 1) + "  " + light.getEquipment().getDisplayName();
            return listRow(name, light == selectedLight, () -> selectLight(light), () -> removeLight(light));
        });
    }

    private void removeLight(StudioLight light) {
        lights.remove(light);
        if (light == selectedLight) {
            selectLight(lights.getAll().isEmpty() ? null : lights.getAll().get(0));
        } else {
            showLights();
        }
    }

    private void showLightPlacement() {
        angle.show(selectedLight.getAngle());
        height.show(selectedLight.getHeight());
        distance.show(selectedLight.getDistance());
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

    // ----- Every frame: read the sliders and scroll bars -----

    @Override
    public void update(float tpf) {
        propList.update();
        backdropList.update();
        lightList.update();

        // Single | on purpose: every slider is checked, so none keeps an unread change for later.
        if (selectedProp != null
                && (propX.changed() | propZ.changed() | propTurn.changed() | propSize.changed())) {
            props.setPlacement(selectedProp, propX.value(), propZ.value(), propTurn.value(), propSize.value());
        }

        if (selectedLight != null) {
            if (power.changed()) {
                lights.setPower(selectedLight, power.value());
            }
            if (colour.changed()) {
                lights.setKelvin(selectedLight, colour.value());
            }
            if (angle.changed() | height.changed() | distance.changed()) {
                lights.setPlacement(selectedLight, angle.value(), height.value(), distance.value());
            }
            // The keyboard can move the light too; keep the sliders showing where it really is.
            showLightPlacement();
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

    // A list row: a name to click (purple when chosen) and a Remove button beside it.
    private static Panel listRow(String name, boolean chosen, Runnable onChoose, Runnable onRemove) {
        Container row = new Container(new SpringGridLayout(Axis.X, Axis.Y, FillMode.First, FillMode.Even));
        Button choose = row.addChild(new Button(name, chosen ? StudioStyle.CHOSEN : StudioStyle.CHOICE));
        choose.addClickCommands(source -> onChoose.run());
        Button remove = row.addChild(new Button("Remove", StudioStyle.QUIET));
        remove.addClickCommands(source -> onRemove.run());
        return row;
    }

    // Runs on the engine thread; the exporter reports back from its writer thread,
    // so the message is handed to the engine thread before touching the label.
    private void exportPng(File file) {
        status.setText("Exporting\u2026");
        exporter.export(file, message -> getApplication().enqueue(() -> status.setText(message)));
    }

    @Override
    protected void onEnable() {
        showPanel();
    }

    @Override
    protected void onDisable() {
        root.removeFromParent();
        rail.removeFromParent();
    }

    @Override
    protected void cleanup(Application app) {
        // Nothing to release; the panels are detached in onDisable.
    }
}
