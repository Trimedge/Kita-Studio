package com.kitastudio.ui;

import com.jme3.app.Application;
import com.jme3.app.SimpleApplication;
import com.jme3.app.state.BaseAppState;
import com.kitastudio.camera.StudioCamera;
import com.kitastudio.io.ImageImporter;
import com.kitastudio.io.PngExporter;
import com.kitastudio.lights.Equipment;
import com.kitastudio.lights.Lights;
import com.kitastudio.lights.StudioLight;
import com.kitastudio.scene.Backdrop;
import com.kitastudio.scene.BuiltInModel;
import com.kitastudio.scene.Subject;
import com.simsilica.lemur.Button;
import com.simsilica.lemur.Container;
import com.simsilica.lemur.Insets3f;
import com.simsilica.lemur.Label;
import com.simsilica.lemur.component.QuadBackgroundComponent;
import java.io.File;
import java.io.IOException;
import java.util.List;

/**
 * The studio's side panel, in the order of the workflow: backdrop, subject, lights, camera, export.
 * It only calls the other parts; it never touches engine lights, nodes or materials (AGENTS.md rule 1).
 */
public class StudioPanel extends BaseAppState {

    private static final float MARGIN = 10f;

    private final Subject subject;
    private final Lights lights;
    private final StudioCamera camera;
    private final Backdrop backdrop;
    private final PngExporter exporter;

    private FileDialogs fileDialogs;
    private Container panel;
    private Container lightList;
    // One button per built-in model, in the same order as BuiltInModel.values().
    private final Button[] subjectButtons = new Button[BuiltInModel.values().length];
    private Label selectedHeader;
    private Button lockButton;
    private Label status;

    private SliderRow power;
    private SliderRow colour;
    private SliderRow angle;
    private SliderRow height;
    private SliderRow distance;
    private SliderRow focalLength;

    private StudioLight selected;

    public StudioPanel(Subject subject, Lights lights, StudioCamera camera, Backdrop backdrop,
                       PngExporter exporter) {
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
        // The style must exist before the first element is created.
        StudioStyle.apply();

        panel = new Container();
        panel.setBackground(new QuadBackgroundComponent(StudioStyle.PANEL));
        panel.setInsets(new Insets3f(8, 10, 10, 10));

        addBackdropSection();
        addSubjectSection();
        addLightSection();
        addSelectedLightSection();
        addCameraSection();
        addOutputSection();

        selectLight(lights.getAll().isEmpty() ? null : lights.getAll().get(0));
    }

    private void addBackdropSection() {
        panel.addChild(new Label("KITA STUDIO"));
        header("BACKDROP");
        Button choose = panel.addChild(new Button("Choose background image..."));
        choose.addClickCommands(source -> fileDialogs.openImage(this::loadBackground));
    }

    private void addSubjectSection() {
        header("SUBJECT");
        Container row = panel.addChild(new Container());
        for (BuiltInModel model : BuiltInModel.values()) {
            Button choose = row.addChild(new Button(""), 0, model.ordinal());
            choose.addClickCommands(source -> {
                subject.show(model);
                showSubjectChoice();
            });
            subjectButtons[model.ordinal()] = choose;
        }
        showSubjectChoice();
    }

    // Marks the model that is in the studio now with ">".
    private void showSubjectChoice() {
        for (BuiltInModel model : BuiltInModel.values()) {
            String marker = model == subject.getCurrentModel() ? "> " : "";
            subjectButtons[model.ordinal()].setText(marker + model.getDisplayName());
        }
    }

    private void addLightSection() {
        header("LIGHTS");
        Container addRow = panel.addChild(new Container());
        int column = 0;
        for (Equipment equipment : Equipment.values()) {
            Button add = addRow.addChild(new Button("+ " + equipment.getDisplayName()), 0, column++);
            // New lights start front-left of the subject, a common starting point for a key light.
            add.addClickCommands(source -> selectLight(lights.add(equipment, -45f, 3f, 4f, 0f, true)));
        }
        Button preset = panel.addChild(new Button("Preset: three-point lighting"));
        preset.addClickCommands(source -> {
            lights.applyThreePoint();
            selectLight(lights.getAll().get(0));
        });
        lightList = panel.addChild(new Container());
    }

    private void addSelectedLightSection() {
        selectedHeader = header("");
        power = new SliderRow(panel, "Power", "%+.1f st", -4, 4, 0, 0.5);
        colour = new SliderRow(panel, "Colour", "%.0f K", 2000, 10000, Lights.DAYLIGHT_KELVIN, 100);
        angle = new SliderRow(panel, "Angle", "%.0f deg", -180, 180, 0, 5);
        height = new SliderRow(panel, "Height", "%.1f m", Lights.MIN_HEIGHT, Lights.MAX_HEIGHT, 3, 0.1);
        distance = new SliderRow(panel, "Distance", "%.1f m", Lights.MIN_DISTANCE, Lights.MAX_DISTANCE, 4, 0.1);
        hint("Keys: J L circle   I K closer/farther   U O height");
    }

    private void addCameraSection() {
        header("CAMERA");
        focalLength = new SliderRow(panel, "Lens", "%.0f mm",
                StudioCamera.MIN_FOCAL_LENGTH, StudioCamera.MAX_FOCAL_LENGTH, camera.getFocalLength(), 5);
        lockButton = panel.addChild(new Button(""));
        lockButton.addClickCommands(source -> {
            camera.setLocked(!camera.isLocked());
            showLockState();
        });
        showLockState();
        hint("Move: W A S D, Q Z up/down. Look: arrow keys or drag the mouse");
    }

    private void addOutputSection() {
        header("OUTPUT");
        Button export = panel.addChild(new Button("Export PNG..."));
        export.addClickCommands(source -> fileDialogs.savePng(this::exportPng));
        status = hint("");
    }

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

    private void selectLight(StudioLight light) {
        selected = light;
        rebuildLightList();
        if (light == null) {
            selectedHeader.setText("NO LIGHT SELECTED");
            return;
        }
        int number = lights.getAll().indexOf(light) + 1;
        selectedHeader.setText("LIGHT " + number + ": " + light.getEquipment().getDisplayName().toUpperCase());
        power.show(light.getStops());
        colour.show(light.getKelvin());
        showPlacement();
    }

    private void showPlacement() {
        angle.show(selected.getAngle());
        height.show(selected.getHeight());
        distance.show(selected.getDistance());
    }

    // One row per light: a button to select it (marked with > when selected) and a button to remove it.
    private void rebuildLightList() {
        lightList.clearChildren();
        List<StudioLight> all = lights.getAll();
        for (int i = 0; i < all.size(); i++) {
            StudioLight light = all.get(i);
            String marker = light == selected ? "> " : "   ";
            Button choose = lightList.addChild(
                    new Button(marker + (i + 1) + ". " + light.getEquipment().getDisplayName()), i, 0);
            choose.addClickCommands(source -> selectLight(light));
            Button remove = lightList.addChild(new Button("Remove"), i, 1);
            remove.addClickCommands(source -> removeLight(light));
        }
        placeTopRight();
    }

    private void removeLight(StudioLight light) {
        lights.remove(light);
        if (light == selected) {
            selectLight(lights.getAll().isEmpty() ? null : lights.getAll().get(0));
        } else {
            rebuildLightList();
        }
    }

    private void showLockState() {
        lockButton.setText(camera.isLocked() ? "Camera locked - click to unlock" : "Lock camera");
    }

    private Label header(String text) {
        return panel.addChild(new Label(text, StudioStyle.HEADER));
    }

    private Label hint(String text) {
        return panel.addChild(new Label(text, StudioStyle.HINT));
    }

    private void showStatus(String message) {
        status.setText(message);
        placeTopRight();
    }

    // Runs on the engine thread (FileDialogs hands the file back with enqueue).
    private void loadBackground(File file) {
        try {
            backdrop.show(ImageImporter.load(file));
            showStatus("Background: " + file.getName());
        } catch (IOException e) {
            showStatus("Could not open: " + e.getMessage());
        }
    }

    // Runs on the engine thread; the exporter reports back from its writer thread,
    // so the message is handed to the engine thread before touching the label.
    private void exportPng(File file) {
        showStatus("Exporting...");
        exporter.export(file, message -> getApplication().enqueue(() -> showStatus(message)));
    }

    // Lemur panels grow downwards from their top-left corner, measured in pixels from the bottom-left.
    // Called after anything that can change the panel's size, not every frame.
    private void placeTopRight() {
        float width = panel.getPreferredSize().x;
        float screenWidth = getApplication().getCamera().getWidth();
        float screenHeight = getApplication().getCamera().getHeight();
        panel.setLocalTranslation(screenWidth - width - MARGIN, screenHeight - MARGIN, 0);
    }

    @Override
    protected void onEnable() {
        ((SimpleApplication) getApplication()).getGuiNode().attachChild(panel);
    }

    @Override
    protected void onDisable() {
        panel.removeFromParent();
    }

    @Override
    protected void cleanup(Application app) {
        // Nothing to release; the panel is detached in onDisable.
    }
}
