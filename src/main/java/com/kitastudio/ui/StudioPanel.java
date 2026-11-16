package com.kitastudio.ui;

import com.jme3.app.Application;
import com.jme3.app.SimpleApplication;
import com.jme3.app.state.BaseAppState;
import com.jme3.math.ColorRGBA;
import com.jme3.math.Vector3f;
import com.kitastudio.camera.StudioCamera;
import com.kitastudio.io.ImageImporter;
import com.kitastudio.io.PngExporter;
import com.kitastudio.lights.Equipment;
import com.kitastudio.lights.Lights;
import com.kitastudio.lights.StudioLight;
import com.kitastudio.scene.Backdrop;
import com.simsilica.lemur.Button;
import com.simsilica.lemur.Container;
import com.simsilica.lemur.DefaultRangedValueModel;
import com.simsilica.lemur.Label;
import com.simsilica.lemur.Slider;
import com.simsilica.lemur.component.QuadBackgroundComponent;
import com.simsilica.lemur.core.VersionedReference;
import java.io.File;
import java.io.IOException;
import java.util.List;
import java.util.Locale;

/**
 * The studio's side panel, in the order of the workflow: backdrop, lights, camera, export.
 * It only calls the other parts; it never touches engine lights, nodes or materials (AGENTS.md rule 1).
 */
public class StudioPanel extends BaseAppState {

    private static final float MARGIN = 10f;
    // Where a newly added light starts: front left of the subject, a little above it.
    private static final Vector3f NEW_LIGHT_POSITION = new Vector3f(-2.5f, 3f, 2.5f);

    private final Lights lights;
    private final StudioCamera camera;
    private final Backdrop backdrop;
    private final PngExporter exporter;

    private FileDialogs fileDialogs;
    private Container panel;
    private Container lightList;
    private Label status;
    private Label powerLabel;
    private Label kelvinLabel;
    private Label focalLabel;
    private Slider powerSlider;
    private Slider kelvinSlider;
    private Slider focalSlider;
    // Lemur sliders do not call us back; instead we check each frame whether their value changed.
    private VersionedReference<Double> powerRef;
    private VersionedReference<Double> kelvinRef;
    private VersionedReference<Double> focalRef;

    private StudioLight selected;

    public StudioPanel(Lights lights, StudioCamera camera, Backdrop backdrop, PngExporter exporter) {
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
        panel = new Container();
        // A dark see-through backing keeps the text readable over a bright scene.
        panel.setBackground(new QuadBackgroundComponent(new ColorRGBA(0f, 0f, 0f, 0.6f)));
        panel.addChild(new Label("Kita Studio"));

        addBackdropSection();
        addLightSection();
        addCameraSection();
        addExportSection();

        status = panel.addChild(new Label("Move the selected light: J L  I K  U O"));
        selectLight(lights.getAll().isEmpty() ? null : lights.getAll().get(0));
    }

    private void addBackdropSection() {
        Button choose = panel.addChild(new Button("Background image..."));
        choose.addClickCommands(source -> fileDialogs.openImage(this::loadBackground));
    }

    private void addLightSection() {
        panel.addChild(new Label("Lights"));
        Container addRow = panel.addChild(new Container());
        int column = 0;
        for (Equipment equipment : Equipment.values()) {
            Button add = addRow.addChild(new Button("+ " + equipment.getDisplayName()), 0, column++);
            add.addClickCommands(source -> selectLight(lights.add(equipment, NEW_LIGHT_POSITION, 0f, true)));
        }
        Button preset = panel.addChild(new Button("Preset: three-point"));
        preset.addClickCommands(source -> {
            lights.applyThreePoint();
            selectLight(lights.getAll().get(0));
        });
        lightList = panel.addChild(new Container());

        powerLabel = panel.addChild(new Label(""));
        powerSlider = panel.addChild(new Slider(new DefaultRangedValueModel(-4, 4, 0)));
        powerSlider.setDelta(0.5);
        powerRef = powerSlider.getModel().createReference();

        kelvinLabel = panel.addChild(new Label(""));
        kelvinSlider = panel.addChild(new Slider(new DefaultRangedValueModel(2000, 10000, Lights.DAYLIGHT_KELVIN)));
        kelvinSlider.setDelta(100);
        kelvinRef = kelvinSlider.getModel().createReference();
    }

    private void addCameraSection() {
        focalLabel = panel.addChild(new Label(""));
        focalSlider = panel.addChild(new Slider(new DefaultRangedValueModel(
                StudioCamera.MIN_FOCAL_LENGTH, StudioCamera.MAX_FOCAL_LENGTH, camera.getFocalLength())));
        focalSlider.setDelta(5);
        focalRef = focalSlider.getModel().createReference();
        showFocalLength();
    }

    private void addExportSection() {
        Button export = panel.addChild(new Button("Export PNG..."));
        export.addClickCommands(source -> fileDialogs.savePng(this::exportPng));
    }

    @Override
    public void update(float tpf) {
        if (powerRef.update() && selected != null) {
            lights.setPower(selected, powerRef.get().floatValue());
            showLightValues();
        }
        if (kelvinRef.update() && selected != null) {
            lights.setKelvin(selected, kelvinRef.get().floatValue());
            showLightValues();
        }
        if (focalRef.update()) {
            camera.setFocalLength(focalRef.get().floatValue());
            showFocalLength();
        }
    }

    private void selectLight(StudioLight light) {
        selected = light;
        rebuildLightList();
        if (light != null) {
            // Move the sliders to this light's values, then mark them as seen so update() does not re-apply them.
            powerSlider.getModel().setValue(light.getStops());
            kelvinSlider.getModel().setValue(light.getKelvin());
            powerRef.update();
            kelvinRef.update();
        }
        showLightValues();
    }

    // One button per light; the selected one is marked with an arrow.
    private void rebuildLightList() {
        lightList.clearChildren();
        List<StudioLight> all = lights.getAll();
        for (int i = 0; i < all.size(); i++) {
            StudioLight light = all.get(i);
            String marker = light == selected ? "> " : "   ";
            Button button = lightList.addChild(
                    new Button(marker + (i + 1) + ". " + light.getEquipment().getDisplayName()));
            button.addClickCommands(source -> selectLight(light));
        }
        placeTopRight();
    }

    private void showLightValues() {
        if (selected == null) {
            powerLabel.setText("Power: no light selected");
            kelvinLabel.setText("Colour: no light selected");
            placeTopRight();
            return;
        }
        powerLabel.setText(String.format(Locale.ROOT, "Power: %+.1f stops", selected.getStops()));
        kelvinLabel.setText(String.format(Locale.ROOT, "Colour: %.0f K", selected.getKelvin()));
        placeTopRight();
    }

    private void showFocalLength() {
        focalLabel.setText(String.format(Locale.ROOT, "Focal length: %.0f mm", camera.getFocalLength()));
        placeTopRight();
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

    // Labels change width as their text changes, so this runs after every change, not every frame.
    // Lemur panels grow downwards from their top-left corner, measured in pixels from the bottom-left.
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
