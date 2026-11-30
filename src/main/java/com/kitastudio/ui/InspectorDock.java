package com.kitastudio.ui;

import com.jme3.math.ColorRGBA;
import com.jme3.math.Vector3f;
import com.kitastudio.camera.ColourFilter;
import com.kitastudio.camera.Effect;
import com.kitastudio.camera.EffectLayer;
import com.kitastudio.camera.EffectSetting;
import com.kitastudio.camera.PostProcessing;
import com.kitastudio.camera.SavedView;
import com.kitastudio.camera.StudioCamera;
import com.kitastudio.camera.ToneControl;
import com.kitastudio.io.LookData;
import com.kitastudio.io.LookLibrary;
import com.kitastudio.lights.Equipment;
import com.kitastudio.lights.Lights;
import com.kitastudio.lights.ReflectorSurface;
import com.kitastudio.lights.StudioLight;
import com.kitastudio.scene.Prop;
import com.kitastudio.scene.Props;
import com.simsilica.lemur.Axis;
import com.simsilica.lemur.GuiGlobals;
import com.simsilica.lemur.Button;
import com.simsilica.lemur.Container;
import com.simsilica.lemur.FillMode;
import com.simsilica.lemur.Label;
import com.simsilica.lemur.Panel;
import com.simsilica.lemur.Insets3f;
import com.simsilica.lemur.TextField;
import com.simsilica.lemur.component.SpringGridLayout;
import com.simsilica.lemur.core.VersionedReference;
import com.simsilica.lemur.text.DocumentModel;
import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

/** The right dock: Scene (the list plus the selected item's settings), Camera, Effects, Notes and Comments tabs. */
final class InspectorDock {

    private enum Tab {
        SCENE("Scene", "Scene", Icon.LAYERS),
        CAMERA("Camera", "Camera", Icon.APERTURE),
        EFFECTS("Effects", "Effects", Icon.WAND),
        NOTES("Notes", "Notes", Icon.NOTES),
        COMMENTS("Comments", "Comments", Icon.COMMENTS);

        final String title;
        final String railName;
        final Icon icon;

        Tab(String title, String railName, Icon icon) {
            this.title = title;
            this.railName = railName;
            this.icon = icon;
        }
    }

    private static final String[] SURFACE_NAMES = surfaceNames();
    // Few enough that the selected item's settings show below the list without scrolling.
    private static final int SCENE_ROWS = 6;

    private final Workspace workspace;
    private final Container panel;
    private final Label title;
    private final ScrollingList sceneList;
    private Container rail;
    // The page itself is drawn by its own clipped view, so it can scroll.
    private final Container pageStart;
    private final ScrollingPage page;
    private final Container scenePage = new Container();
    // Inside the Scene page, under the list.
    private final Container propertiesPage = new Container();
    private final Container cameraPage;
    private final Container effectsPage;
    private final NotesPage notesPage;
    private final CommentsPage commentsPage;
    private Tab tab = Tab.SCENE;

    private final List<Scrubber> itemScrubbers = new ArrayList<>();
    // Null unless a text prop is selected.
    private TextField textEditor;
    private VersionedReference<DocumentModel> textEdits;
    private static final ColorRGBA[] TEXT_COLOURS = {
        Props.DEFAULT_TEXT_COLOUR, new ColorRGBA(0.02f, 0.02f, 0.02f, 1f),
        new ColorRGBA(0.40f, 0.40f, 0.40f, 1f), new ColorRGBA(0.75f, 0.06f, 0.06f, 1f),
        new ColorRGBA(0.85f, 0.60f, 0.15f, 1f)};

    private Scrubber focalLength;
    // Over indexes into StudioCamera.APERTURES, shown as f-numbers.
    private Scrubber aperture;
    private Scrubber focusDistance;
    private Scrubber exposure;
    private Scrubber whiteBalance;
    // Cached: values() allocates and update() runs every frame (AGENTS.md rule 3).
    private static final ToneControl[] TONES = ToneControl.values();
    private final Scrubber[] tone = new Scrubber[TONES.length];
    private Container tripodChoice;
    private Container flatChoice;
    private Container viewLights;

    private ScrollingList layerList;
    private Container layerDetail;
    private EffectLayer chosenLayer;
    private boolean pickingEffect;
    private Scrubber layerStrength;
    // The chosen effect layer's other settings, in the order of Effect.getSettings(); empty for colour filters.
    private final List<Scrubber> layerSettings = new ArrayList<>();
    private ScrollingList lookList;
    private final LookLibrary looks = LookLibrary.forUser();
    // Read from disk when the library changes, not every time the page is shown.
    private List<LookData> savedLooks = List.of();

    InspectorDock(Workspace workspace) {
        this.workspace = workspace;
        panel = new Container(new SpringGridLayout(Axis.Y, Axis.X, FillMode.None, FillMode.Even), StudioStyle.DOCK);
        Container header = panel.addChild(Widgets.row());
        title = header.addChild(new Label(Tab.SCENE.title, StudioStyle.DOCK_TITLE));
        Button fold = header.addChild(Widgets.iconButton(Icon.PANEL_RIGHT_CLOSE));
        fold.addClickCommands(source -> workspace.setInspectorOpen(false));

        pageStart = panel.addChild(new Container());
        page = new ScrollingPage(workspace.getApplication());
        Container sceneCard = Widgets.card(scenePage, "Objects and lights");
        sceneList = new ScrollingList(sceneCard, SCENE_ROWS);
        // Objects stay above lights, so a drop across the two is ignored.
        sceneList.setOnDrag(this::moveSceneRow);
        Widgets.hint(sceneCard, "Click an item to select it, or drag it to change the order. Locked items can't be moved in the view.");
        scenePage.addChild(propertiesPage);
        cameraPage = buildCamera();
        effectsPage = buildEffects();
        notesPage = new NotesPage(workspace);
        commentsPage = new CommentsPage(workspace);
        showTab(Tab.SCENE);
    }

    Container panel() {
        return panel;
    }

    Container buildRail() {
        rail = new Container(new SpringGridLayout(Axis.Y, Axis.X, FillMode.None, FillMode.Even), StudioStyle.RAIL);
        markRail();
        return rail;
    }

    void markRail() {
        if (rail == null) {
            return;
        }
        rail.clearChildren();
        boolean names = workspace.areRailLabelsShown();
        for (Tab each : Tab.values()) {
            boolean open = workspace.isInspectorOpen() && each == tab;
            Button button = rail.addChild(Widgets.railButton(each.icon, names ? each.railName : null, open));
            button.addClickCommands(source -> {
                if (workspace.isInspectorOpen() && tab == each) {
                    workspace.setInspectorOpen(false);
                } else {
                    showTab(each);
                    workspace.setInspectorOpen(true);
                }
            });
        }
    }

    void showSelection() {
        showSceneList();
        buildProperties();
        // Picking something on the Camera or Effects tab opens the Scene tab, where its settings are.
        if (workspace.selected() != null && (tab == Tab.CAMERA || tab == Tab.EFFECTS)) {
            showTab(Tab.SCENE);
        }
    }

    /** After the lights were swapped for another camera's: redraws the list without leaving the open tab. */
    void showSceneItems() {
        showSceneList();
        buildProperties();
    }

    private void showSceneList() {
        List<Prop> props = workspace.props.getAll();
        List<StudioLight> lights = workspace.lights.getAll();
        int count = props.size() + lights.size();
        if (count == 0) {
            sceneList.show(1, index -> new Label("The scene is empty", StudioStyle.HINT));
            return;
        }
        sceneList.show(count, index -> {
            if (index < props.size()) {
                Prop prop = props.get(index);
                return Widgets.listRow(Icon.BOX, prop.getName(), prop == workspace.selected(),
                        () -> workspace.select(prop),
                        () -> {
                            workspace.props.remove(prop);
                            workspace.sceneChanged();
                        },
                        prop.isLocked(), () -> workspace.setLocked(prop, !prop.isLocked()));
            }
            StudioLight light = lights.get(index - props.size());
            return Widgets.listRow(Widgets.iconFor(light.getEquipment()), light.getName(),
                    light == workspace.selected(),
                    () -> workspace.select(light),
                    () -> {
                        workspace.lights.remove(light);
                        workspace.sceneChanged();
                    },
                    light.isLocked(), () -> workspace.setLocked(light, !light.isLocked()));
        });
        Object selected = workspace.selected();
        int position = selected instanceof Prop prop ? props.indexOf(prop)
                : selected instanceof StudioLight light ? props.size() + lights.indexOf(light) : -1;
        if (position >= 0) {
            sceneList.scrollTo(position);
        }
    }

    private void moveSceneRow(int from, int to) {
        List<Prop> props = workspace.props.getAll();
        int objects = props.size();
        if (from < objects && to < objects) {
            workspace.props.move(props.get(from), to - from);
        } else if (from >= objects && to >= objects) {
            workspace.lights.move(workspace.lights.getAll().get(from - objects), to - from);
        } else {
            return;
        }
        showSceneList();
        workspace.noteActivity();
    }

    private void showTab(Tab newTab) {
        tab = newTab;
        title.setText(newTab.title);
        page.show(switch (newTab) {
            case SCENE -> scenePage;
            case CAMERA -> cameraPage;
            case EFFECTS -> effectsPage;
            case NOTES -> notesPage.page();
            case COMMENTS -> commentsPage.page();
        });
        markRail();
    }

    // Nearest of the lens's third stops.
    private static int apertureIndex(float fNumber) {
        int nearest = 0;
        for (int i = 1; i < StudioCamera.APERTURES.length; i++) {
            if (Math.abs(StudioCamera.APERTURES[i] - fNumber) < Math.abs(StudioCamera.APERTURES[nearest] - fNumber)) {
                nearest = i;
            }
        }
        return nearest;
    }

    private void buildProperties() {
        propertiesPage.clearChildren();
        itemScrubbers.clear();
        textEditor = null;
        textEdits = null;
        Object selected = workspace.selected();
        if (selected instanceof Prop prop) {
            // Titled "Text": the words change as the user types.
            Container card = Widgets.card(propertiesPage, prop.getKind() == Prop.Kind.TEXT ? "Text" : prop.getName());
            if (prop.getKind() == Prop.Kind.TEXT) {
                // The words and their colour go first, in the same card, so everything fits a small window.
                showTextControls(card, prop);
            }
            itemScrubbers.add(scrubber(card, "Left / right", "%+.1f m", -Props.MAX_OFFSET, Props.MAX_OFFSET, 0, 0.1,
                    prop.getX()));
            itemScrubbers.add(scrubber(card, "Front / back", "%+.1f m", -Props.MAX_OFFSET, Props.MAX_OFFSET, 0, 0.1,
                    prop.getZ()));
            itemScrubbers.add(scrubber(card, "Height", "%.2f m", 0, Props.MAX_HEIGHT, 0, 0.01, prop.getY()));
            itemScrubbers.add(scrubber(card, "Turn", "%.0f\u00B0", -180, 180, 0, 5, prop.getTurn()));
            float defaultSize = prop.getKind() == Prop.Kind.TEXT ? Props.DEFAULT_TEXT_SIZE : Props.DEFAULT_SIZE;
            itemScrubbers.add(scrubber(card, "Size", "%.1f m", Props.MIN_SIZE, Props.MAX_SIZE, defaultSize,
                    0.1, prop.getSize()));
            if (prop.getKind() != Prop.Kind.TEXT) {
                Widgets.hint(card, "Hold Shift and drag in the view to lift it.");
            }
        } else if (selected instanceof StudioLight light) {
            Container card = Widgets.card(propertiesPage, light.getEquipment().getDisplayName());
            Equipment equipment = light.getEquipment();
            boolean reflector = equipment.isReflector();
            if (reflector) {
                Widgets.options(Widgets.optionsTrack(card), SURFACE_NAMES, light.getSurface().ordinal(),
                        index -> workspace.lights.setSurface(light, ReflectorSurface.values()[index]));
            } else {
                itemScrubbers.add(scrubber(card, "Power", "%+.1f stops", -4, 4, 0, 0.5, light.getStops()));
                itemScrubbers.add(scrubber(card, "Colour", "%.0f K", 2000, 10000, Lights.DAYLIGHT_KELVIN, 100,
                        light.getKelvin()));
            }
            itemScrubbers.add(scrubber(card, "Angle around", "%.0f\u00B0", -180, 180, reflector ? 50 : -45, 5,
                    light.getAngle()));
            itemScrubbers.add(scrubber(card, "Height", "%.1f m", Lights.MIN_HEIGHT, Lights.MAX_HEIGHT,
                    reflector ? 1 : 3, 0.1, light.getHeight()));
            itemScrubbers.add(scrubber(card, "Distance", "%.1f m", Lights.MIN_DISTANCE, Lights.MAX_DISTANCE,
                    reflector ? 1.5 : 4, 0.1, light.getDistance()));
            if (equipment.hasSize()) {
                itemScrubbers.add(scrubber(card, equipment.getSizeName(), equipment.getSizeFormat(),
                        equipment.getMinSize(), equipment.getMaxSize(), equipment.getDefaultSize(),
                        equipment.getSizeStep(), light.getSize()));
            }
            if (reflector) {
                Widgets.hint(card, "It gets brighter the more light falls on it.");
            }
        } else {
            Container card = Widgets.card(propertiesPage, "Nothing selected");
            Widgets.hint(card, "Pick something in the list above,");
            Widgets.hint(card, "or add something from the library on the left.");
        }
    }

    private void showTextControls(Container card, Prop prop) {
        textEditor = card.addChild(new TextField(prop.getText()));
        textEdits = textEditor.getDocumentModel().createReference();
        int chosen = TEXT_COLOURS.length;
        for (int i = 0; i < TEXT_COLOURS.length; i++) {
            if (TEXT_COLOURS[i].equals(prop.getColour())) {
                chosen = i;
            }
        }
        Widgets.colourChips(card, TEXT_COLOURS, chosen, (index, chip) -> {
            if (index < TEXT_COLOURS.length) {
                workspace.props.setColour(prop, TEXT_COLOURS[index]);
                buildProperties();
                return;
            }
            float top = chip.getWorldTranslation().y;
            ColourWheel.openBeside("Text colour", panel, false, top, prop.getColour(),
                    colour -> workspace.props.setColour(prop, colour));
            // The custom chip turns purple once the wheel has been used; redrawn the next time the card opens.
        });
    }

    private static Scrubber scrubber(Container card, String name, String format, double min, double max,
                                     double defaultValue, double step, double current) {
        Scrubber scrubber = new Scrubber(card, name, format, min, max, defaultValue, step);
        scrubber.show(current);
        return scrubber;
    }

    private Container buildCamera() {
        Container page = new Container();
        StudioCamera camera = workspace.camera;
        PostProcessing post = workspace.post;

        Container lens = Widgets.card(page, "Lens");
        focalLength = new Scrubber(lens, "Focal length", "%.0f mm", StudioCamera.MIN_FOCAL_LENGTH,
                StudioCamera.MAX_FOCAL_LENGTH, StudioCamera.DEFAULT_FOCAL_LENGTH, 1);
        focalLength.show(camera.getFocalLength());
        aperture = new Scrubber(lens, "Aperture", "%.0f", 0, StudioCamera.APERTURES.length - 1,
                apertureIndex(StudioCamera.DEFAULT_APERTURE), 1);
        aperture.setLabel(index -> StudioCamera.apertureName(StudioCamera.APERTURES[(int) Math.round(index)]));
        aperture.show(apertureIndex(camera.getAperture()));
        focusDistance = scrubber(lens, "Focus distance", "%.1f m", StudioCamera.MIN_FOCUS_DISTANCE,
                StudioCamera.MAX_FOCUS_DISTANCE, StudioCamera.DEFAULT_FOCUS_DISTANCE, 0.1, camera.getFocusDistance());
        Button focus = lens.addChild(Widgets.button(Icon.FOCUS, "Focus on selected", StudioStyle.CHOICE));
        focus.addClickCommands(source -> workspace.focusOnSelected());
        Widgets.hint(lens, "Lower f-numbers blur the background more.");

        Container view = Widgets.card(page, "View");
        flatChoice = Widgets.optionsTrack(view);
        showFlat();
        Widgets.hint(view, "Flat view has no perspective: things keep their size at any distance. Zoom with Focus "
                + "distance (or the wheel when orbiting). Depth blur, Contact shadows and Haze are off in flat view.");

        Container roll = Widgets.card(page, "Roll");
        Container turns = roll.addChild(Widgets.evenRow());
        Button rollLeft = turns.addChild(Widgets.button(Icon.CHEVRON_LEFT, "Left", StudioStyle.CHOICE));
        Widgets.wrap(rollLeft, Widgets.HALF_CARD_WIDTH);
        rollLeft.addClickCommands(source -> workspace.rollCamera(-Workspace.ROLL_STEP_DEGREES));
        Button rollRight = turns.addChild(Widgets.button(Icon.CHEVRON_RIGHT, "Right", StudioStyle.CHOICE));
        Widgets.wrap(rollRight, Widgets.HALF_CARD_WIDTH);
        rollRight.addClickCommands(source -> workspace.rollCamera(Workspace.ROLL_STEP_DEGREES));
        Button level = roll.addChild(Widgets.button(Icon.RESET, "Level horizon", StudioStyle.CHOICE));
        level.addClickCommands(source -> workspace.levelCamera());
        Widgets.hint(roll, "Tilts the camera 5\u00B0 a click. Keys: , . and R.");

        Container exposureCard = Widgets.card(page, "Exposure");
        exposure = new Scrubber(exposureCard, "Exposure", "%+.1f EV", -3, 3, 0, 0.1);
        whiteBalance = new Scrubber(exposureCard, "White balance", "%.0f K", 2500, 10000,
                PostProcessing.DEFAULT_WHITE_BALANCE, 100);
        Widgets.hint(exposureCard, "Match the lights' Kelvin to get true white.");

        Container toneCard = Widgets.card(page, "Tone");
        for (ToneControl control : TONES) {
            tone[control.ordinal()] = scrubber(toneCard, control.getDisplayName(), "%+.0f", ToneControl.MIN,
                    ToneControl.MAX, 0, 1, post.getTone(control));
        }
        Widgets.hint(toneCard, "Get the lighting right first, then fine-tune here.");

        Container tripod = Widgets.card(page, "Tripod");
        tripodChoice = Widgets.optionsTrack(tripod);
        showTripod();
        Widgets.hint(tripod, "When locked, the keys and mouse won't move the camera.");

        Container lightsCard = Widgets.card(page, "Lights for this camera");
        viewLights = lightsCard.addChild(new Container());
        showViewLights();
        return page;
    }

    private void showTripod() {
        Widgets.options(tripodChoice, new String[] {"Free to move", "Locked"}, workspace.camera.isLocked() ? 1 : 0,
                index -> workspace.camera.setLocked(index == 1));
    }

    private void showFlat() {
        Widgets.options(flatChoice, new String[] {"Perspective", "Flat (2D)"}, workspace.camera.isFlat() ? 1 : 0,
                index -> workspace.setFlatView(index == 1));
    }

    // Cleared inside its own click: fine, as the options track already rebuilds itself on a click.
    private void showViewLights() {
        viewLights.clearChildren();
        SavedView open = workspace.openCamera();
        if (open == null) {
            Widgets.hint(viewLights, "Main uses the shared lights. Open a saved view's tab to give that camera "
                    + "lights of its own.");
            return;
        }
        Widgets.options(Widgets.optionsTrack(viewLights), new String[] {"Shared", "Own"},
                open.getLights() == null ? 0 : 1, index -> workspace.setOwnLights(index == 1));
        Widgets.hint(viewLights, "Own: changing lights here leaves the other cameras alone. Going back to Shared "
                + "drops them; Undo brings them back.");
    }

    void refresh() {
        focalLength.show(workspace.camera.getFocalLength());
        aperture.show(apertureIndex(workspace.camera.getAperture()));
        focusDistance.show(workspace.camera.getFocusDistance());
        exposure.show(workspace.post.getExposure());
        whiteBalance.show(workspace.post.getWhiteBalance());
        for (ToneControl control : TONES) {
            tone[control.ordinal()].show(workspace.post.getTone(control));
        }
        showTripod();
        showFlat();
        showViewLights();
        showEffects();
        notesPage.refresh();
        commentsPage.refresh();
    }

    private Container buildEffects() {
        Container page = new Container();
        Container lookCard = Widgets.card(page, "Looks");
        lookList = new ScrollingList(lookCard, 3);
        Button saveLook = lookCard.addChild(Widgets.button(Icon.SAVE, "Save look\u2026", StudioStyle.CHOICE));
        saveLook.addClickCommands(source -> askLookName());
        Widgets.hint(lookCard, "A look saves your layers and tone. Click one to use it.");
        savedLooks = looks.list();
        showLooks();

        Container listCard = Widgets.card(page, "Layers");
        layerList = new ScrollingList(listCard, 5);
        layerList.setOnDrag((from, to) -> {
            EffectLayer layer = workspace.post.getLayers().get(stackIndex(from));
            workspace.post.moveLayer(layer, stackIndex(to));
            chosenLayer = layer;
            showEffects();
        });
        Container add = listCard.addChild(Widgets.evenRow());
        Button addEffect = add.addChild(Widgets.button(Icon.PLUS, "Effect", StudioStyle.CHOICE));
        Widgets.wrap(addEffect, Widgets.HALF_CARD_WIDTH);
        addEffect.addClickCommands(source -> {
            pickingEffect = !pickingEffect;
            showEffects();
        });
        Button addFilter = add.addChild(Widgets.button(Icon.PALETTE, "Colour filter", StudioStyle.CHOICE));
        Widgets.wrap(addFilter, Widgets.HALF_CARD_WIDTH);
        addFilter.addClickCommands(source -> {
            chosenLayer = workspace.post.addColourFilter(ColourFilter.WARM);
            pickingEffect = false;
            showEffects();
        });
        Widgets.hint(listCard, "Drag to change the order. Layers higher up go on top.");
        layerDetail = page.addChild(new Container());
        showEffects();
        return page;
    }

    // The list shows the top layer first, like a photo editor; the stack itself starts at the bottom.
    private int stackIndex(int row) {
        return workspace.post.getLayers().size() - 1 - row;
    }

    private void showEffects() {
        List<EffectLayer> layers = workspace.post.getLayers();
        if (!layers.contains(chosenLayer)) {
            chosenLayer = layers.isEmpty() ? null : layers.get(layers.size() - 1);
        }
        if (layers.isEmpty()) {
            layerList.show(1, row -> new Label("No layers yet", StudioStyle.HINT));
        } else {
            layerList.show(layers.size(), row -> layerRow(layers.get(stackIndex(row))));
        }

        layerDetail.clearChildren();
        layerStrength = null;
        layerSettings.clear();
        if (pickingEffect) {
            showEffectPicker();
        } else if (chosenLayer != null) {
            showChosenLayer();
        }
    }

    private Panel layerRow(EffectLayer layer) {
        PostProcessing post = workspace.post;
        Container row = Widgets.row();
        Button name = row.addChild(Widgets.button(iconFor(layer),
                layer.getName(), layer == chosenLayer ? StudioStyle.CHOSEN : StudioStyle.CHOICE));
        name.addClickCommands(source -> {
            chosenLayer = layer;
            pickingEffect = false;
            showEffects();
        });
        Button eye = row.addChild(Widgets.iconButton(layer.isVisible() ? Icon.EYE : Icon.EYE_OFF));
        eye.addClickCommands(source -> {
            post.setVisible(layer, !layer.isVisible());
            showEffects();
        });
        Button remove = row.addChild(Widgets.iconButton(Icon.TRASH));
        remove.addClickCommands(source -> {
            post.removeLayer(layer);
            showEffects();
        });
        return row;
    }

    private static Icon iconFor(EffectLayer layer) {
        if (layer.isLut()) {
            return Icon.SLIDERS;
        }
        return layer.isColourFilter() ? Icon.PALETTE : Icon.SPARKLES;
    }

    private void showLooks() {
        if (savedLooks.isEmpty()) {
            lookList.show(1, row -> new Label("No saved looks yet", StudioStyle.HINT));
            return;
        }
        lookList.show(savedLooks.size(), row -> {
            LookData look = savedLooks.get(row);
            return Widgets.listRow(Icon.WAND, look.name, false, () -> useLook(look), () -> deleteLook(look));
        });
    }

    private void askLookName() {
        float width = 340f;
        Widgets.showDialog("Save look", width, dialog -> {
            dialog.addChild(new Label("Name", StudioStyle.HINT));
            TextField name = dialog.addChild(new TextField("My look"));
            Label note = dialog.addChild(new Label("Saving under an existing name replaces that look.",
                    StudioStyle.HINT));
            note.setMaxWidth(width - 2 * Widgets.DIALOG_PADDING);
            Button cancel = Widgets.button(Icon.CLOSE, "Cancel", StudioStyle.CHOICE);
            cancel.addClickCommands(source -> GuiGlobals.getInstance().getPopupState().closePopup(dialog));
            Button save = Widgets.button(Icon.CHECK, "Save", StudioStyle.PRIMARY);
            Widgets.buttonRow(dialog, width, cancel, save);
            save.addClickCommands(source -> {
                GuiGlobals.getInstance().getPopupState().closePopup(dialog);
                saveLook(name.getText().strip());
            });
            GuiGlobals.getInstance().requestFocus(name);
        });
    }

    private void saveLook(String name) {
        if (name.isEmpty()) {
            workspace.status("A look needs a name");
            return;
        }
        boolean replacing = looks.exists(name);
        try {
            looks.save(SceneSession.captureLook(workspace, name));
            savedLooks = looks.list();
            showLooks();
            workspace.status((replacing ? "Replaced look " : "Saved look ") + name);
        } catch (IOException e) {
            workspace.showError("Could not save the look", "Could not save the look: " + e.getMessage(), e);
        }
    }

    void useLook(LookData look) {
        List<String> problems = SceneSession.applyLook(workspace, look);
        chosenLayer = null;
        pickingEffect = false;
        refresh();
        workspace.status(problems.isEmpty() ? "Look: " + look.name
                : "Look: " + look.name + "; could not restore: " + String.join(", ", problems));
    }

    private void deleteLook(LookData look) {
        try {
            looks.delete(look.name);
            savedLooks = looks.list();
            showLooks();
            workspace.status("Deleted look " + look.name);
        } catch (IOException e) {
            workspace.showError("Could not delete the look", "Could not delete the look: " + e.getMessage(), e);
        }
    }

    // Runs on the engine thread (FileDialogs hands the file back with enqueue).
    private void importLut(File file) {
        try {
            chosenLayer = workspace.post.addLut(workspace.loadLut(file));
            pickingEffect = false;
            showEffects();
            workspace.status("LUT: " + file.getName());
        } catch (IOException e) {
            workspace.showError("Could not add the LUT", "Could not open " + file.getName() + ": "
                    + e.getMessage(), e);
        }
    }

    // A name too long for half the card gets a row of its own.
    private void showEffectPicker() {
        Container card = Widgets.card(layerDetail, "Add an effect");
        Widgets.hint(card, "New effects go on top. You can add the same one more than once.");
        for (Effect.Group group : Effect.Group.values()) {
            Label heading = card.addChild(new Label(group.getDisplayName(), StudioStyle.SCRUBBER_NAME));
            heading.setInsets(new Insets3f(10, 0, 4, 0));
            // A grid, not a row per pair, so both columns line up whatever the names' lengths.
            Container grid = card.addChild(new Container(
                    new SpringGridLayout(Axis.Y, Axis.X, FillMode.Even, FillMode.Even)));
            List<Button> wide = new ArrayList<>();
            int index = 0;
            for (Effect effect : Effect.values()) {
                if (effect.getGroup() != group) {
                    continue;
                }
                Button button = new Button(effect.getDisplayName(), StudioStyle.CHOICE);
                button.addClickCommands(source -> {
                    chosenLayer = workspace.post.addEffect(effect);
                    pickingEffect = false;
                    showEffects();
                });
                if (button.getPreferredSize().x > Widgets.HALF_CARD_WIDTH) {
                    wide.add(button);
                    continue;
                }
                // Same width for every button, so the columns match in every group.
                button.setPreferredSize(new Vector3f(Widgets.HALF_CARD_WIDTH, button.getPreferredSize().y, 0f));
                grid.addChild(button, index / 2, index % 2);
                index++;
            }
            for (Button button : wide) {
                card.addChild(button);
            }
        }
        Label own = card.addChild(new Label("Your own", StudioStyle.SCRUBBER_NAME));
        own.setInsets(new Insets3f(10, 0, 4, 0));
        Button lut = card.addChild(Widgets.button(Icon.FOLDER_OPEN, "Import a LUT (.cube)\u2026", StudioStyle.CHOICE));
        lut.addClickCommands(source -> workspace.files.openLut(this::importLut));
        Widgets.hint(card, "Colour grades from Photoshop, Resolve and other programs.");
    }

    private void showChosenLayer() {
        PostProcessing post = workspace.post;
        EffectLayer layer = chosenLayer;
        Container card = Widgets.card(layerDetail, layer.getName() + (layer.isVisible() ? "" : "  \u00B7  hidden"));
        Widgets.hint(card, layer.getDescription());
        if (layer.isColourFilter()) {
            // CUSTOM is the last filter, so the wheel chip at the end has CUSTOM's index.
            ColourFilter[] filters = ColourFilter.values();
            ColorRGBA[] colours = new ColorRGBA[filters.length - 1];
            for (int i = 0; i < colours.length; i++) {
                colours[i] = filters[i].getColour();
            }
            Widgets.colourChips(card, colours, layer.getColourFilter().ordinal(), (index, chip) -> {
                float top = chip.getWorldTranslation().y;
                post.setColourFilter(layer, filters[index]);
                showEffects();
                if (filters[index] == ColourFilter.CUSTOM) {
                    // Dragging only changes the filter's colour, so nothing is rebuilt while it moves.
                    ColourWheel.openBeside("Custom colour", panel, false, top, layer.getFilterColour(),
                            colour -> post.setCustomColour(layer, colour));
                }
            });
        }
        // A LUT starts at full strength, so double-clicking puts it back there.
        float startStrength = layer.isLut() ? 100 : PostProcessing.DEFAULT_STRENGTH * 100;
        layerStrength = new Scrubber(card, "Strength", "%.0f%%", 0, 100, startStrength, 5);
        layerStrength.show(layer.getStrength() * 100);
        if (layer.getEffect() != null) {
            List<EffectSetting> settings = layer.getEffect().getSettings();
            for (int i = 0; i < settings.size(); i++) {
                EffectSetting setting = settings.get(i);
                Scrubber scrubber = new Scrubber(card, setting.name(), setting.format(), setting.min(),
                        setting.max(), setting.defaultValue(), setting.step());
                scrubber.show(layer.getSetting(i));
                layerSettings.add(scrubber);
            }
        }
        Button clear = card.addChild(Widgets.button(Icon.RESET, "Remove all layers", StudioStyle.CHOICE));
        clear.addClickCommands(source -> {
            post.clearLayers();
            showEffects();
        });
    }

    void update(float tpf) {
        if (panel.getParent() == null) {
            page.update(0f, 0f, 0f, 0f, tpf);
        } else {
            // From just under the header to the dock's bottom edge (its background keeps a margin there too).
            float top = pageStart.getWorldTranslation().y;
            float bottom = panel.getWorldTranslation().y - panel.getSize().y + StudioStyle.DOCK_MARGIN;
            page.update(pageStart.getWorldTranslation().x, bottom, pageStart.getSize().x, top - bottom, tpf);
        }
        sceneList.update();
        layerList.update();
        lookList.update();
        notesPage.update();
        readItemScrubbers();
        // Blank text is ignored until something is typed.
        if (textEdits != null && textEdits.update() && workspace.selected() instanceof Prop prop) {
            workspace.props.setText(prop, textEditor.getText());
            showSceneList();
        }

        if (focalLength.changed()) {
            workspace.camera.setFocalLength(focalLength.value());
        }
        if (aperture.changed()) {
            workspace.camera.setAperture(StudioCamera.APERTURES[Math.round(aperture.value())]);
        }
        if (focusDistance.changed()) {
            workspace.camera.setFocusDistance(focusDistance.value());
        }
        if (exposure.changed()) {
            workspace.post.setExposure(exposure.value());
        }
        if (whiteBalance.changed()) {
            workspace.post.setWhiteBalance(whiteBalance.value());
        }
        for (ToneControl control : TONES) {
            if (tone[control.ordinal()].changed()) {
                workspace.post.setTone(control, tone[control.ordinal()].value());
            }
        }
        if (layerStrength != null && layerStrength.changed()) {
            workspace.post.setStrength(chosenLayer, layerStrength.value() / 100f);
        }
        for (int i = 0; i < layerSettings.size(); i++) {
            if (layerSettings.get(i).changed()) {
                workspace.post.setSetting(chosenLayer, i, layerSettings.get(i).value());
            }
        }
    }

    void render() {
        page.render();
    }

    private void readItemScrubbers() {
        if (itemScrubbers.isEmpty()) {
            return;
        }
        // Check every scrubber (no early stop), so none keeps an unread change for later.
        boolean anyChanged = false;
        for (Scrubber scrubber : itemScrubbers) {
            anyChanged |= scrubber.changed();
        }
        Object selected = workspace.selected();
        if (selected instanceof Prop prop) {
            if (anyChanged) {
                // Scrubbers in order: left/right, front/back, height, turn, size.
                workspace.props.setPlacement(prop, value(0), value(2), value(1), value(3), value(4));
            }
        } else if (selected instanceof StudioLight light) {
            // Scrubbers in order: power and colour (lights only), angle, height, distance, then size.
            int place = light.getEquipment().isReflector() ? 0 : 2;
            if (anyChanged) {
                if (place == 2) {
                    workspace.lights.setPower(light, value(0));
                    workspace.lights.setKelvin(light, value(1));
                }
                workspace.lights.setPlacement(light, value(place), value(place + 1), value(place + 2));
                if (itemScrubbers.size() > place + 3) {
                    workspace.lights.setSize(light, value(place + 3));
                }
            }
            // The keyboard can move the light too; keep the bars showing where it really is.
            itemScrubbers.get(place).show(light.getAngle());
            itemScrubbers.get(place + 1).show(light.getHeight());
            itemScrubbers.get(place + 2).show(light.getDistance());
        }
    }

    private float value(int index) {
        return itemScrubbers.get(index).value();
    }

    private static String[] surfaceNames() {
        ReflectorSurface[] surfaces = ReflectorSurface.values();
        String[] names = new String[surfaces.length];
        for (int i = 0; i < surfaces.length; i++) {
            names[i] = surfaces[i].getDisplayName();
        }
        return names;
    }
}
