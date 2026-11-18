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
import com.kitastudio.lights.Equipment;
import com.kitastudio.lights.Lights;
import com.kitastudio.lights.ReflectorSurface;
import com.kitastudio.lights.StudioLight;
import com.kitastudio.scene.Prop;
import com.kitastudio.scene.Props;
import com.simsilica.lemur.Axis;
import com.simsilica.lemur.Button;
import com.simsilica.lemur.Container;
import com.simsilica.lemur.FillMode;
import com.simsilica.lemur.Label;
import com.simsilica.lemur.Panel;
import com.simsilica.lemur.GuiGlobals;
import com.simsilica.lemur.Insets3f;
import com.simsilica.lemur.TextField;
import com.simsilica.lemur.component.SpringGridLayout;
import com.simsilica.lemur.core.VersionedReference;
import com.simsilica.lemur.text.DocumentModel;
import java.util.ArrayList;
import java.util.List;

/** The right dock: Scene (what is in the shot), Properties, Camera and Effects tabs, with an icon rail at the edge. */
final class InspectorDock {

    private enum Tab {
        SCENE("In the shot", "Scene", Icon.LAYERS),
        PROPERTIES("Properties", "Properties", Icon.SLIDERS),
        CAMERA("Camera", "Camera", Icon.APERTURE),
        EFFECTS("Effects", "Effects", Icon.WAND);

        // Shown at the top of the dock while the tab is open.
        final String title;
        // The short name under the rail icon, when the rails show names.
        final String railName;
        final Icon icon;

        Tab(String title, String railName, Icon icon) {
            this.title = title;
            this.railName = railName;
            this.icon = icon;
        }
    }

    private static final String[] TAB_NAMES = {"Scene", "Properties", "Camera", "Effects"};
    private static final String[] SURFACE_NAMES = surfaceNames();
    // Rows the scene list shows before it scrolls.
    private static final int SCENE_ROWS = 12;

    private final Workspace workspace;
    private final Container panel;
    private final Label title;
    private final ScrollingList sceneList;
    private final Container tabs;
    private Container rail;
    // Marks where the page starts; the page itself is drawn by its own clipped view, so it can scroll.
    private final Container pageStart;
    private final ScrollingPage page;
    private final Container scenePage = new Container();
    private final Container propertiesPage = new Container();
    private final Container cameraPage;
    private final Container effectsPage;
    private Tab tab = Tab.PROPERTIES;

    // Properties of the selected item: rebuilt whenever the selection changes.
    private final List<Scrubber> itemScrubbers = new ArrayList<>();
    // A text prop's words: the box, and a reference that notices when they are edited (null otherwise).
    private TextField textEditor;
    private VersionedReference<DocumentModel> textEdits;
    // Colours offered for text: white, black, grey, red, gold; the palette chip opens the wheel.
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
    // Kept once: values() makes a new array each call, and update() runs every frame (AGENTS.md rule 3).
    private static final ToneControl[] TONES = ToneControl.values();
    // Indexed by ToneControl.ordinal().
    private final Scrubber[] tone = new Scrubber[TONES.length];
    private Container tripodChoice;
    private ScrollingList viewList;
    private Container viewHint;

    private ScrollingList layerList;
    // Below the layer list: the effect picker while adding, otherwise the chosen layer's settings.
    private Container layerDetail;
    private EffectLayer chosenLayer;
    private boolean pickingEffect;
    // The chosen layer's strength; null while no layer is chosen.
    private Scrubber layerStrength;
    // The chosen effect layer's other settings, in the order of Effect.getSettings(); empty for colour filters.
    private final List<Scrubber> layerSettings = new ArrayList<>();

    InspectorDock(Workspace workspace) {
        this.workspace = workspace;
        panel = new Container(new SpringGridLayout(Axis.Y, Axis.X, FillMode.None, FillMode.Even), StudioStyle.DOCK);
        Container header = panel.addChild(Widgets.row());
        title = header.addChild(new Label(Tab.PROPERTIES.title, StudioStyle.DOCK_TITLE));
        Button fold = header.addChild(Widgets.iconButton(Icon.PANEL_RIGHT_CLOSE));
        fold.addClickCommands(source -> workspace.setInspectorOpen(false));

        tabs = Widgets.optionsTrack(panel);
        pageStart = panel.addChild(new Container());
        page = new ScrollingPage(workspace.getApplication());
        Container sceneCard = Widgets.card(scenePage, "Objects and lights");
        sceneList = new ScrollingList(sceneCard, SCENE_ROWS);
        // Dropping a row onto another moves it there; objects stay above lights, so a drop across the two is ignored.
        sceneList.setOnDrag(this::moveSceneRow);
        Widgets.hint(sceneCard, "Click to select; drag to reorder; the padlock stops it moving in the view");
        cameraPage = buildCamera();
        effectsPage = buildEffects();
        showTabs();
        showTab(Tab.PROPERTIES);
    }

    Container panel() {
        return panel;
    }

    Container buildRail() {
        rail = new Container(new SpringGridLayout(Axis.Y, Axis.X, FillMode.None, FillMode.Even), StudioStyle.RAIL);
        markRail();
        return rail;
    }

    /** Redraws the rail so the open tab's icon is purple (none with the dock folded), with names if wanted. */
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
                    showTabs();
                    workspace.setInspectorOpen(true);
                }
            });
        }
    }

    /** Redraws the scene list and the Properties tab for the current selection. */
    void showSelection() {
        showSceneList();
        buildProperties();
        // Picking something on the Camera or Effects tab opens its properties; the Scene tab stays, for its list.
        if (workspace.selected() != null && (tab == Tab.CAMERA || tab == Tab.EFFECTS)) {
            showTab(Tab.PROPERTIES);
            showTabs();
        }
    }

    // Objects first, then lights; arrows move the selected one within its group.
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

    // A row of the scene list was dropped onto another: objects come first, then lights.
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

    private void showTabs() {
        Widgets.options(tabs, TAB_NAMES, tab.ordinal(), index -> showTab(Tab.values()[index]));
    }

    private void showTab(Tab newTab) {
        tab = newTab;
        title.setText(newTab.title);
        page.show(switch (newTab) {
            case SCENE -> scenePage;
            case PROPERTIES -> propertiesPage;
            case CAMERA -> cameraPage;
            case EFFECTS -> effectsPage;
        });
        markRail();
    }

    // The aperture slider's position for an f-number: the nearest of the lens's third stops.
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
            // Text cards are titled "Text": the words change as the user types, and are in the box below.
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
                Widgets.hint(card, "Shift + drag in the view lifts it");
            }
        } else if (selected instanceof StudioLight light) {
            Container card = Widgets.card(propertiesPage, light.getEquipment().getDisplayName());
            Equipment equipment = light.getEquipment();
            // A reflector has no power or colour of its own: only its surface and where it stands.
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
                Widgets.hint(card, "Brightness comes from the lights that reach it");
            }
        } else {
            Container card = Widgets.card(propertiesPage, "Nothing selected");
            Widgets.hint(card, "Pick an item in the list above,");
            Widgets.hint(card, "or add one from the library on the left.");
        }
    }

    // A text prop's words (edited live, see update()) and the colour of its letters.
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
        Widgets.hint(lens, "Low f-numbers blur more beyond the focus");

        Container exposureCard = Widgets.card(page, "Exposure");
        exposure = new Scrubber(exposureCard, "Exposure", "%+.1f EV", -3, 3, 0, 0.1);
        whiteBalance = new Scrubber(exposureCard, "White balance", "%.0f K", 2500, 10000,
                PostProcessing.DEFAULT_WHITE_BALANCE, 100);
        Widgets.hint(exposureCard, "Set to the lights' Kelvin for true white");

        // After exposure, as in a photo editor: these shape the brightness the lights made.
        Container toneCard = Widgets.card(page, "Tone");
        for (ToneControl control : TONES) {
            tone[control.ordinal()] = scrubber(toneCard, control.getDisplayName(), "%+.0f", ToneControl.MIN,
                    ToneControl.MAX, 0, 1, post.getTone(control));
        }
        Widgets.hint(toneCard, "Finishing touches: light the shot first");

        Container tripod = Widgets.card(page, "Tripod");
        tripodChoice = Widgets.optionsTrack(tripod);
        showTripod();
        Widgets.hint(tripod, "Locked: keys and mouse can't move it");

        Container saved = Widgets.card(page, "Saved views");
        viewList = new ScrollingList(saved, 4);
        viewHint = saved.addChild(new Container());
        Button save = saved.addChild(Widgets.button(Icon.PLUS, "Save this view\u2026", StudioStyle.CHOICE));
        save.addClickCommands(source -> askViewName());
        showViews();
        return page;
    }

    // The saved views, which are also the camera tabs above the view: click one to open its tab, or the bin to
    // forget it. The open tab's view is purple.
    private void showViews() {
        List<SavedView> views = workspace.views.getAll();
        viewList.show(views.size(), index -> {
            SavedView view = views.get(index);
            return Widgets.listRow(Icon.CAMERA, view.getName(), view == workspace.openCamera(),
                    () -> workspace.showCamera(view), () -> workspace.removeView(view));
        });
        viewHint.clearChildren();
        if (views.isEmpty()) {
            Widgets.hint(viewHint, "Bookmark the camera, lens and crop");
            Widgets.hint(viewHint, "to come back to this shot later.");
        }
    }

    // The name is typed in a popup window, because keys typed into the dock would also move the camera.
    private void askViewName() {
        Widgets.showDialog("Save view", 320f, dialog -> {
            Widgets.hint(dialog, "Name");
            TextField name = dialog.addChild(new TextField(workspace.views.nextName()));
            Container buttons = dialog.addChild(Widgets.evenRow());
            buttons.setInsets(new Insets3f(14, 0, 0, 0));
            Button cancel = buttons.addChild(Widgets.button(Icon.CLOSE, "Cancel", StudioStyle.CHOICE));
            cancel.addClickCommands(source -> GuiGlobals.getInstance().getPopupState().closePopup(dialog));
            Button save = buttons.addChild(Widgets.button(Icon.CHECK, "Save view", StudioStyle.PRIMARY));
            save.addClickCommands(source -> {
                GuiGlobals.getInstance().getPopupState().closePopup(dialog);
                workspace.saveView(name.getText());
                showViews();
            });
            GuiGlobals.getInstance().requestFocus(name);
        });
    }

    private void showTripod() {
        Widgets.options(tripodChoice, new String[] {"Free to move", "Locked"}, workspace.camera.isLocked() ? 1 : 0,
                index -> workspace.camera.setLocked(index == 1));
    }

    /** Shows the camera and effect settings as they are now, for example after opening a saved scene. */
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
        showViews();
        showEffects();
    }

    private Container buildEffects() {
        Container page = new Container();
        Container listCard = Widgets.card(page, "Layers");
        layerList = new ScrollingList(listCard, 5);
        // Dropping a row onto another moves that layer to its place in the stack.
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
        Widgets.hint(listCard, "Drag to reorder; upper layers go on top");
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
        Button name = row.addChild(Widgets.button(layer.isColourFilter() ? Icon.PALETTE : Icon.SPARKLES,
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

    // Every effect under its group's heading, two to a row in even columns; a name too long for half the card
    // gets a row of its own below them. Clicking one puts it on top of the stack.
    private void showEffectPicker() {
        Container card = Widgets.card(layerDetail, "Add an effect");
        Widgets.hint(card, "Goes on top; any effect can be added again");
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
                // The same width for every button, so the columns match in every group and share the spare width.
                button.setPreferredSize(new Vector3f(Widgets.HALF_CARD_WIDTH, button.getPreferredSize().y, 0f));
                grid.addChild(button, index / 2, index % 2);
                index++;
            }
            for (Button button : wide) {
                card.addChild(button);
            }
        }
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
        layerStrength = new Scrubber(card, "Strength", "%.0f%%", 0, 100, PostProcessing.DEFAULT_STRENGTH * 100, 5);
        layerStrength.show(layer.getStrength() * 100);
        if (!layer.isColourFilter()) {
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

    // Every frame: reads the scrubbers, scroll bars and text box, and places the page under the tabs.
    void update(float tpf) {
        if (panel.getParent() == null) {
            page.update(0f, 0f, 0f, 0f, tpf);
        } else {
            // From just under the tabs to the dock's bottom edge (its background keeps a margin there too).
            float top = pageStart.getWorldTranslation().y;
            float bottom = panel.getWorldTranslation().y - panel.getSize().y + StudioStyle.DOCK_MARGIN;
            page.update(pageStart.getWorldTranslation().x, bottom, pageStart.getSize().x, top - bottom, tpf);
        }
        sceneList.update();
        layerList.update();
        viewList.update();
        readItemScrubbers();
        // The letters follow the text box as the user types (blank text is ignored until something is typed).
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

    /** Call after every update, just before drawing. */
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
