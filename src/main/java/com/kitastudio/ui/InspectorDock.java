package com.kitastudio.ui;

import com.kitastudio.camera.Effect;
import com.kitastudio.camera.PostProcessing;
import com.kitastudio.camera.StudioCamera;
import com.kitastudio.lights.Equipment;
import com.kitastudio.lights.Lights;
import com.kitastudio.lights.StudioLight;
import com.kitastudio.scene.Prop;
import com.kitastudio.scene.Props;
import com.simsilica.lemur.Axis;
import com.simsilica.lemur.Button;
import com.simsilica.lemur.Container;
import com.simsilica.lemur.FillMode;
import com.simsilica.lemur.Label;
import com.simsilica.lemur.Panel;
import com.simsilica.lemur.component.SpringGridLayout;
import java.util.ArrayList;
import java.util.List;

/**
 * The right dock. At the top, everything in the scene (objects and lights), like a layers panel;
 * below it three tabs: Properties of the selected item, Camera (lens, exposure, white balance, tripod)
 * and Effects. An icon rail along the window's right edge mirrors the library's rail on the left:
 * one icon per tab, which opens the dock on that tab, or folds it away when that tab is already open.
 */
final class InspectorDock {

    private enum Tab {
        PROPERTIES(Icon.SLIDERS),
        CAMERA(Icon.APERTURE),
        EFFECTS(Icon.WAND);

        final Icon icon;

        Tab(Icon icon) {
            this.icon = icon;
        }
    }

    private final Workspace workspace;
    private final Container panel;
    private final ScrollingList sceneList;
    private final Container tabs;
    private Container rail;
    private final Container pageHolder;
    private final Container propertiesPage = new Container();
    private final Container cameraPage;
    private final Container effectsPage;
    private Tab tab = Tab.PROPERTIES;

    // Properties of the selected item: rebuilt whenever the selection changes.
    private final List<Scrubber> itemScrubbers = new ArrayList<>();

    private Scrubber focalLength;
    private Scrubber exposure;
    private Scrubber whiteBalance;
    private Container tripodChoice;

    private ScrollingList effectList;
    private Container effectCard;
    private Effect chosenEffect = Effect.values()[0];
    private Scrubber effectStrength;

    InspectorDock(Workspace workspace) {
        this.workspace = workspace;
        panel = new Container(new SpringGridLayout(Axis.Y, Axis.X, FillMode.None, FillMode.Even), StudioStyle.DOCK);
        Container header = panel.addChild(Widgets.row());
        header.addChild(new Label("Scene", StudioStyle.DOCK_TITLE));
        Button fold = header.addChild(Widgets.iconButton(Icon.PANEL_RIGHT_CLOSE));
        fold.addClickCommands(source -> workspace.setInspectorOpen(false));

        Container sceneCard = Widgets.card(panel, "In the shot");
        sceneList = new ScrollingList(sceneCard, 4);

        tabs = Widgets.optionsTrack(panel);
        pageHolder = panel.addChild(new Container());
        cameraPage = buildCamera();
        effectsPage = buildEffects();
        showTabs();
        showTab(Tab.PROPERTIES);
    }

    Container panel() {
        return panel;
    }

    /** Builds the icon rail for the window's right edge. */
    Container buildRail() {
        rail = new Container(new SpringGridLayout(Axis.Y, Axis.X, FillMode.None, FillMode.Even), StudioStyle.RAIL);
        markRail();
        return rail;
    }

    /** Redraws the rail so the open tab's icon is purple; with the dock folded, none is. */
    void markRail() {
        if (rail == null) {
            return;
        }
        rail.clearChildren();
        for (Tab each : Tab.values()) {
            boolean open = workspace.isInspectorOpen() && each == tab;
            Button button = rail.addChild(new Button("",
                    open ? StudioStyle.CHOSEN_RAIL_BUTTON : StudioStyle.RAIL_BUTTON));
            button.setIcon(Icons.component(each.icon, open ? StudioStyle.ACCENT : StudioStyle.MUTED));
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

    // ----- The scene list and the selected item -----

    /** Redraws the scene list and the Properties tab for the current selection. */
    void showSelection() {
        showSceneList();
        buildProperties();
        if (workspace.selected() != null && tab != Tab.PROPERTIES) {
            showTab(Tab.PROPERTIES);
            showTabs();
        }
    }

    // Objects first, then lights; the selected one in purple with arrows to move it up or down its group,
    // each with a bin to remove it.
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
                        steps -> {
                            workspace.props.move(prop, steps);
                            showSceneList();
                        });
            }
            StudioLight light = lights.get(index - props.size());
            return Widgets.listRow(Widgets.iconFor(light.getEquipment()), light.getName(),
                    light == workspace.selected(),
                    () -> workspace.select(light),
                    () -> {
                        workspace.lights.remove(light);
                        workspace.sceneChanged();
                    },
                    steps -> {
                        workspace.lights.move(light, steps);
                        showSceneList();
                    });
        });
        Object selected = workspace.selected();
        int position = selected instanceof Prop prop ? props.indexOf(prop)
                : selected instanceof StudioLight light ? props.size() + lights.indexOf(light) : -1;
        if (position >= 0) {
            sceneList.scrollTo(position);
        }
    }

    // ----- Tabs -----

    private void showTabs() {
        Widgets.options(tabs, new String[] {"Properties", "Camera", "Effects"}, tab.ordinal(),
                index -> showTab(Tab.values()[index]));
    }

    private void showTab(Tab newTab) {
        tab = newTab;
        pageHolder.clearChildren();
        pageHolder.addChild(switch (newTab) {
            case PROPERTIES -> propertiesPage;
            case CAMERA -> cameraPage;
            case EFFECTS -> effectsPage;
        });
        markRail();
    }

    // ----- Properties -----

    private void buildProperties() {
        propertiesPage.clearChildren();
        itemScrubbers.clear();
        Object selected = workspace.selected();
        if (selected instanceof Prop prop) {
            Container card = Widgets.card(propertiesPage, prop.getName());
            itemScrubbers.add(scrubber(card, "Left / right", "%+.1f m", -Props.MAX_OFFSET, Props.MAX_OFFSET, 0, 0.1,
                    prop.getX()));
            itemScrubbers.add(scrubber(card, "Front / back", "%+.1f m", -Props.MAX_OFFSET, Props.MAX_OFFSET, 0, 0.1,
                    prop.getZ()));
            itemScrubbers.add(scrubber(card, "Turn", "%.0f\u00B0", -180, 180, 0, 5, prop.getTurn()));
            itemScrubbers.add(scrubber(card, "Size", "%.1f m", Props.MIN_SIZE, Props.MAX_SIZE, Props.DEFAULT_SIZE,
                    0.1, prop.getSize()));
            Widgets.hint(card, "Drag, scroll, or double-click to reset");
        } else if (selected instanceof StudioLight light) {
            Container card = Widgets.card(propertiesPage, light.getEquipment().getDisplayName());
            itemScrubbers.add(scrubber(card, "Power", "%+.1f stops", -4, 4, 0, 0.5, light.getStops()));
            itemScrubbers.add(scrubber(card, "Colour", "%.0f K", 2000, 10000, Lights.DAYLIGHT_KELVIN, 100,
                    light.getKelvin()));
            itemScrubbers.add(scrubber(card, "Angle around", "%.0f\u00B0", -180, 180, -45, 5, light.getAngle()));
            itemScrubbers.add(scrubber(card, "Height", "%.1f m", Lights.MIN_HEIGHT, Lights.MAX_HEIGHT, 3, 0.1,
                    light.getHeight()));
            itemScrubbers.add(scrubber(card, "Distance", "%.1f m", Lights.MIN_DISTANCE, Lights.MAX_DISTANCE, 4, 0.1,
                    light.getDistance()));
            Equipment equipment = light.getEquipment();
            if (equipment.hasSize()) {
                itemScrubbers.add(scrubber(card, equipment.getSizeName(), equipment.getSizeFormat(),
                        equipment.getMinSize(), equipment.getMaxSize(), equipment.getDefaultSize(),
                        equipment.getSizeStep(), light.getSize()));
            }
        } else {
            Container card = Widgets.card(propertiesPage, "Nothing selected");
            Widgets.hint(card, "Pick an item in the list above,");
            Widgets.hint(card, "or add one from the library on the left.");
        }
    }

    private static Scrubber scrubber(Container card, String name, String format, double min, double max,
                                     double defaultValue, double step, double current) {
        Scrubber scrubber = new Scrubber(card, name, format, min, max, defaultValue, step);
        scrubber.show(current);
        return scrubber;
    }

    // ----- Camera -----

    private Container buildCamera() {
        Container page = new Container();
        StudioCamera camera = workspace.camera;
        PostProcessing post = workspace.post;

        Container lens = Widgets.card(page, "Lens and exposure");
        focalLength = new Scrubber(lens, "Focal length", "%.0f mm", StudioCamera.MIN_FOCAL_LENGTH,
                StudioCamera.MAX_FOCAL_LENGTH, StudioCamera.DEFAULT_FOCAL_LENGTH, 1);
        focalLength.show(camera.getFocalLength());
        exposure = new Scrubber(lens, "Exposure", "%+.1f EV", -3, 3, 0, 0.1);
        whiteBalance = new Scrubber(lens, "White balance", "%.0f K", 2500, 10000,
                PostProcessing.DEFAULT_WHITE_BALANCE, 100);
        Widgets.hint(lens, "Set to the lights' Kelvin for true white");

        Container tripod = Widgets.card(page, "Tripod");
        tripodChoice = Widgets.optionsTrack(tripod);
        showTripod();
        Widgets.hint(tripod, "Locked: keys and mouse can't move it");
        return page;
    }

    private void showTripod() {
        Widgets.options(tripodChoice, new String[] {"Free to move", "Locked"}, workspace.camera.isLocked() ? 1 : 0,
                index -> workspace.camera.setLocked(index == 1));
    }

    /** Shows the camera and effect settings as they are now, for example after opening a saved scene. */
    void refresh() {
        focalLength.show(workspace.camera.getFocalLength());
        exposure.show(workspace.post.getExposure());
        whiteBalance.show(workspace.post.getWhiteBalance());
        showTripod();
        showEffects();
    }

    // ----- Effects -----

    private Container buildEffects() {
        Container page = new Container();
        Container listCard = Widgets.card(page, "Picture effects");
        effectList = new ScrollingList(listCard, 5);
        // Dropping a row onto another moves that effect to its place in the order.
        effectList.setOnDrag((from, to) -> {
            Effect effect = workspace.post.getEffectOrder().get(from);
            workspace.post.moveEffect(effect, to - from);
            chosenEffect = effect;
            showEffects();
        });
        Widgets.hint(listCard, "Applied top to bottom; drag a row to reorder");
        effectCard = page.addChild(new Container(StudioStyle.CARD));
        showEffects();
        return page;
    }

    // Each row: the effect's name to pick it for adjusting, and an eye to switch it on or off.
    private void showEffects() {
        List<Effect> effects = workspace.post.getEffectOrder();
        PostProcessing post = workspace.post;
        effectList.show(effects.size(), index -> {
            Effect effect = effects.get(index);
            Container row = Widgets.row();
            Button name = row.addChild(Widgets.button(Icon.SPARKLES, effect.getDisplayName(),
                    effect == chosenEffect ? StudioStyle.CHOSEN : StudioStyle.CHOICE));
            name.addClickCommands(source -> {
                chosenEffect = effect;
                showEffects();
            });
            Button eye = row.addChild(Widgets.iconButton(post.isEnabled(effect) ? Icon.EYE : Icon.EYE_OFF));
            eye.addClickCommands(source -> {
                post.setEnabled(effect, !post.isEnabled(effect));
                chosenEffect = effect;
                showEffects();
            });
            return (Panel) row;
        });
        showChosenEffect();
    }

    private void showChosenEffect() {
        PostProcessing post = workspace.post;
        effectCard.clearChildren();
        String state = post.isEnabled(chosenEffect) ? "  \u00B7  on" : "  \u00B7  off";
        effectCard.addChild(new Label(chosenEffect.getDisplayName() + state, StudioStyle.CARD_TITLE));
        Widgets.hint(effectCard, chosenEffect.getDescription());
        effectStrength = new Scrubber(effectCard, "Strength", "%.0f%%", 0, 100,
                PostProcessing.DEFAULT_STRENGTH * 100, 5);
        effectStrength.show(post.getStrength(chosenEffect) * 100);
        Button allOff = effectCard.addChild(Widgets.button(Icon.RESET, "Turn all effects off", StudioStyle.CHOICE));
        allOff.addClickCommands(source -> {
            post.clearEffects();
            showEffects();
        });
    }

    // ----- Every frame: read the scrubbers and scroll bars -----

    void update() {
        sceneList.update();
        effectList.update();
        readItemScrubbers();

        if (focalLength.changed()) {
            workspace.camera.setFocalLength(focalLength.value());
        }
        if (exposure.changed()) {
            workspace.post.setExposure(exposure.value());
        }
        if (whiteBalance.changed()) {
            workspace.post.setWhiteBalance(whiteBalance.value());
        }
        if (effectStrength.changed()) {
            workspace.post.setStrength(chosenEffect, effectStrength.value() / 100f);
        }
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
                workspace.props.setPlacement(prop, value(0), value(1), value(2), value(3));
            }
        } else if (selected instanceof StudioLight light) {
            if (anyChanged) {
                workspace.lights.setPower(light, value(0));
                workspace.lights.setKelvin(light, value(1));
                workspace.lights.setPlacement(light, value(2), value(3), value(4));
                if (itemScrubbers.size() > 5) {
                    workspace.lights.setSize(light, value(5));
                }
            }
            // The keyboard can move the light too; keep the bars showing where it really is.
            itemScrubbers.get(2).show(light.getAngle());
            itemScrubbers.get(3).show(light.getHeight());
            itemScrubbers.get(4).show(light.getDistance());
        }
    }

    private float value(int index) {
        return itemScrubbers.get(index).value();
    }
}
