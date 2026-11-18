package com.kitastudio.ui;

import com.jme3.math.ColorRGBA;
import com.jme3.math.Vector2f;
import com.jme3.texture.Texture;
import com.jme3.texture.Texture2D;
import com.jme3.texture.plugins.AWTLoader;
import com.kitastudio.camera.Quality;
import com.kitastudio.io.ImageImporter;
import com.kitastudio.io.SettingsStore;
import com.kitastudio.lights.Equipment;
import com.kitastudio.lights.LightingSetup;
import com.kitastudio.lights.StudioLight;
import com.kitastudio.scene.BackdropImage;
import com.kitastudio.scene.BuiltInSet;
import com.kitastudio.scene.BuiltInModel;
import com.kitastudio.scene.PremadeBackdrop;
import com.kitastudio.scene.Prop;
import com.kitastudio.scene.Props;
import com.kitastudio.scene.StageSet;
import com.simsilica.lemur.Axis;
import com.simsilica.lemur.Button;
import com.simsilica.lemur.Container;
import com.simsilica.lemur.FillMode;
import com.simsilica.lemur.HAlignment;
import com.simsilica.lemur.Label;
import com.simsilica.lemur.component.IconComponent;
import com.simsilica.lemur.component.SpringGridLayout;
import java.io.File;
import java.io.IOException;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/** The left dock: Objects, Backdrops, 3D sets, Lighting and Settings pages, opened from the icon rail. */
final class LibraryDock {

    private enum Page {
        OBJECTS("Objects", Icon.BOX),
        BACKDROPS("Backdrops", Icon.IMAGE),
        SETS("3D sets", Icon.ARMCHAIR),
        LIGHTING("Lighting", Icon.LIGHTBULB),
        SETTINGS("Settings", Icon.SETTINGS);

        // Shown at the top of the dock, and under the rail icon when the rails show names.
        final String title;
        final Icon icon;

        Page(String title, Icon icon) {
            this.title = title;
            this.icon = icon;
        }
    }

    // Backdrop thumbnails: drawn at twice their screen size for sharpness.
    private static final int THUMB_WIDTH = 144;
    private static final int THUMB_HEIGHT = 80;

    private final Workspace workspace;
    private final Container panel;
    private final Label title;
    // Marks where the page starts; the page itself is drawn by its own clipped view, so a tall page scrolls.
    private final Container pageStart;
    private final ScrollingPage pageView;
    private final Map<Page, Container> pages = new EnumMap<>(Page.class);
    private final Map<PremadeBackdrop, Texture2D> thumbnails = new EnumMap<>(PremadeBackdrop.class);
    private Container rail;
    private Page page = Page.OBJECTS;

    private Container studioThumbs;
    private Container placeThumbs;
    private ScrollingList importedBackdrops;
    private Container stageChoice;
    private Container floorChoice;
    private Container sizeChoice;
    private Container setsPage;
    // The set's left/right, front/back, turn and scale sliders; empty while no set is up.
    private final List<Scrubber> setScrubbers = new java.util.ArrayList<>();

    LibraryDock(Workspace workspace) {
        this.workspace = workspace;
        panel = new Container(new SpringGridLayout(Axis.Y, Axis.X, FillMode.None, FillMode.Even), StudioStyle.DOCK);
        Container header = panel.addChild(Widgets.row());
        title = header.addChild(new Label("", StudioStyle.DOCK_TITLE));
        Button fold = header.addChild(Widgets.iconButton(Icon.PANEL_LEFT_CLOSE));
        fold.addClickCommands(source -> workspace.setLibraryOpen(false));
        pageStart = panel.addChild(new Container());
        // Made before the studio's PopupLayer, so menus and windows draw above it.
        pageView = new ScrollingPage(workspace.getApplication());

        pages.put(Page.OBJECTS, buildObjects());
        pages.put(Page.BACKDROPS, buildBackdrops());
        pages.put(Page.SETS, buildSets());
        pages.put(Page.LIGHTING, buildLighting());
        pages.put(Page.SETTINGS, buildSettings());
        showPage(Page.OBJECTS);
    }

    Container panel() {
        return panel;
    }

    Container buildRail() {
        rail = new Container(new SpringGridLayout(Axis.Y, Axis.X, FillMode.None, FillMode.Even), StudioStyle.RAIL);
        markRail();
        return rail;
    }

    /** Redraws the rail so the open page's icon is purple, with names under the icons if the user wants them. */
    void markRail() {
        rail.clearChildren();
        boolean names = workspace.areRailLabelsShown();
        for (Page each : Page.values()) {
            boolean open = workspace.isLibraryOpen() && each == page;
            Button button = rail.addChild(Widgets.railButton(each.icon, names ? each.title : null, open));
            button.addClickCommands(source -> {
                if (workspace.isLibraryOpen() && page == each) {
                    workspace.setLibraryOpen(false);
                } else {
                    showPage(each);
                    workspace.setLibraryOpen(true);
                }
            });
        }
    }

    // Every frame: places the page under the header and reads the lists and sliders.
    void update(float tpf) {
        if (panel.getParent() == null) {
            pageView.update(0f, 0f, 0f, 0f, tpf);
        } else {
            // From just under the header to the dock's bottom edge (its background keeps a margin there too).
            float top = pageStart.getWorldTranslation().y;
            float bottom = panel.getWorldTranslation().y - panel.getSize().y + StudioStyle.DOCK_MARGIN;
            pageView.update(pageStart.getWorldTranslation().x, bottom, pageStart.getSize().x, top - bottom, tpf);
        }
        importedBackdrops.update();
        readSetScrubbers();
    }

    /** Call after every update, just before drawing. */
    void render() {
        pageView.render();
    }

    private void readSetScrubbers() {
        if (setScrubbers.isEmpty()) {
            return;
        }
        // Check every slider (no early stop), so none keeps an unread change for later.
        boolean anyChanged = false;
        for (Scrubber scrubber : setScrubbers) {
            anyChanged |= scrubber.changed();
        }
        if (anyChanged) {
            workspace.stageSet.setPlacement(setScrubbers.get(0).value(), setScrubbers.get(1).value(),
                    setScrubbers.get(2).value(), setScrubbers.get(3).value());
        }
    }

    private void showPage(Page newPage) {
        page = newPage;
        title.setText(newPage.title);
        pageView.show(pages.get(newPage));
    }

    private Container buildObjects() {
        Container objects = new Container();
        Container builtIn = Widgets.card(objects, "Built-in models");
        Widgets.hint(builtIn, "Click to add; add as many as you like");
        Container grid = builtIn.addChild(grid());
        for (BuiltInModel model : BuiltInModel.values()) {
            int index = model.ordinal();
            Button add = grid.addChild(Widgets.button(Icon.PLUS, model.getDisplayName(), StudioStyle.BUTTON),
                    index / 2, index % 2);
            Widgets.wrap(add, Widgets.HALF_CARD_WIDTH);
            add.addClickCommands(source -> propAdded(workspace.props.add(model)));
        }

        Container yours = Widgets.card(objects, "Your models");
        Button importModel = yours.addChild(Widgets.button(Icon.UPLOAD, "Import 3D model\u2026", StudioStyle.BUTTON));
        importModel.addClickCommands(source -> workspace.files.openModel(this::importModel));
        Widgets.hint(yours, "glTF, GLB or OBJ files");
        Widgets.hint(yours, "Textures beside the file load too");

        Container extras = Widgets.card(objects, "Text and cutouts");
        Container row = extras.addChild(Widgets.evenRow());
        Button text = row.addChild(Widgets.button(Icon.TYPE, "Add text", StudioStyle.BUTTON));
        Widgets.wrap(text, Widgets.HALF_CARD_WIDTH);
        text.addClickCommands(source -> propAdded(workspace.props.addText("Text", Props.DEFAULT_TEXT_COLOUR)));
        Button cutout = row.addChild(Widgets.button(Icon.SCISSORS, "Cutout\u2026", StudioStyle.BUTTON));
        Widgets.wrap(cutout, Widgets.HALF_CARD_WIDTH);
        cutout.addClickCommands(source -> workspace.files.openImage(this::importCutout));
        Widgets.hint(extras, "Edit the words in Properties on the right");
        Widgets.hint(extras, "Cutouts: PNGs with see-through backgrounds");
        return objects;
    }

    // Runs on the engine thread (FileDialogs hands the file back with enqueue).
    private void importCutout(File file) {
        try {
            propAdded(workspace.props.addCutout(file, ImageImporter.load(file)));
        } catch (IOException e) {
            workspace.status("Could not open: " + e.getMessage());
        }
    }

    private void propAdded(Prop prop) {
        workspace.sceneChanged();
        workspace.select(prop);
        workspace.status("Added " + prop.getName());
    }

    // Runs on the engine thread (FileDialogs hands the file back with enqueue).
    private void importModel(File file) {
        try {
            propAdded(workspace.props.importFile(file));
        } catch (IOException e) {
            workspace.status(e.getMessage());
        }
    }

    private Container buildBackdrops() {
        Container backdrops = new Container();
        studioThumbs = Widgets.card(backdrops, "Studio paper").addChild(grid());
        placeThumbs = Widgets.card(backdrops, "Places").addChild(grid());

        Container yours = Widgets.card(backdrops, "Your pictures");
        importedBackdrops = new ScrollingList(yours, 2);
        Button importImage = yours.addChild(Widgets.button(Icon.IMAGE_PLUS, "Import picture\u2026", StudioStyle.BUTTON));
        importImage.addClickCommands(source -> workspace.files.openImage(this::importBackdrop));

        Container stage = Widgets.card(backdrops, "Stage");
        stageChoice = stage.addChild(Widgets.row());
        floorChoice = Widgets.optionsTrack(stage);
        showFloorChoice();
        showBackdrops();
        return backdrops;
    }

    private void showFloorChoice() {
        Widgets.options(floorChoice, new String[] {"Floor shown", "Floor hidden"},
                workspace.floor.isVisible() ? 0 : 1, index -> workspace.floor.setVisible(index == 0));
    }

    /** Redraws everything that depends on the scene, for example after opening a saved scene. */
    void refresh() {
        showBackdrops();
        showFloorChoice();
        showSets();
    }

    private void showBackdrops() {
        studioThumbs.clearChildren();
        placeThumbs.clearChildren();
        int studio = 0;
        int place = 0;
        for (PremadeBackdrop premade : PremadeBackdrop.values()) {
            boolean studioPaper = premade.getCategory() == PremadeBackdrop.Category.STUDIO;
            Container target = studioPaper ? studioThumbs : placeThumbs;
            int index = studioPaper ? studio++ : place++;
            target.addChild(thumbnail(premade), index / 3, index % 3);
        }

        List<BackdropImage> imported = workspace.backdrop.getImported();
        if (imported.isEmpty()) {
            importedBackdrops.show(1, index -> new Label("None imported yet", StudioStyle.HINT));
        } else {
            importedBackdrops.show(imported.size(), index -> {
                BackdropImage image = imported.get(index);
                return Widgets.listRow(Icon.IMAGE, image.getName(), workspace.backdrop.isShowing(image),
                        () -> {
                            workspace.backdrop.show(image);
                            showBackdrops();
                        },
                        () -> {
                            workspace.backdrop.remove(image);
                            showBackdrops();
                        });
            });
        }

        stageChoice.clearChildren();
        Button none = stageChoice.addChild(Widgets.button(Icon.CLOSE, "No backdrop",
                workspace.backdrop.isEmpty() ? StudioStyle.CHOSEN : StudioStyle.CHOICE));
        none.addClickCommands(source -> {
            workspace.backdrop.showNone();
            showBackdrops();
        });
    }

    private Button thumbnail(PremadeBackdrop premade) {
        Button button = new Button("", workspace.backdrop.isShowing(premade) ? StudioStyle.CHOSEN_THUMB
                : StudioStyle.THUMB);
        Texture2D texture = thumbnails.computeIfAbsent(premade, this::makeThumbnail);
        IconComponent picture = new IconComponent(texture, new Vector2f(0.5f, 0.5f), 0f, 0f, 0.01f, false);
        picture.setHAlignment(HAlignment.Center);
        button.setIcon(picture);
        button.addClickCommands(source -> {
            workspace.backdrop.show(premade);
            workspace.status("Backdrop: " + premade.getDisplayName());
            showBackdrops();
        });
        return button;
    }

    private Texture2D makeThumbnail(PremadeBackdrop premade) {
        Texture2D texture = new Texture2D(new AWTLoader().load(premade.preview(THUMB_WIDTH, THUMB_HEIGHT), true));
        texture.setMinFilter(Texture.MinFilter.BilinearNoMipMaps);
        return texture;
    }

    // Runs on the engine thread (FileDialogs hands the file back with enqueue).
    private void importBackdrop(File file) {
        try {
            workspace.backdrop.add(file, ImageImporter.load(file));
            showBackdrops();
            importedBackdrops.scrollTo(workspace.backdrop.getImported().size() - 1);
            workspace.status("Backdrop: " + file.getName());
        } catch (IOException e) {
            workspace.status("Could not open: " + e.getMessage());
        }
    }

    private Container buildSets() {
        setsPage = new Container();
        showSets();
        return setsPage;
    }

    private void showSets() {
        setsPage.clearChildren();
        StageSet stage = workspace.stageSet;

        // Kept compact so the page, with the placing sliders, fits a 720-pixel-high window.
        Container sweep = Widgets.card(setsPage, "Studio sweep");
        ColorRGBA[] sweeps = {StageSet.WHITE_SWEEP, StageSet.GREY_SWEEP, StageSet.BLACK_SWEEP};
        int chosen = -1;
        if (stage.getKind() == StageSet.Kind.SWEEP) {
            chosen = sweeps.length;
            for (int i = 0; i < sweeps.length; i++) {
                if (sweeps[i].equals(stage.getSweepColour())) {
                    chosen = i;
                }
            }
        }
        Widgets.colourChips(sweep, sweeps, chosen, (index, chip) -> {
            float top = chip.getWorldTranslation().y;
            if (index < sweeps.length) {
                stage.showSweep(sweeps[index]);
                workspace.status("3D set: " + new String[] {"white", "grey", "black"}[index] + " sweep");
                showSets();
                return;
            }
            stage.showSweep(stage.getSweepColour());
            showSets();
            ColourWheel.openBeside("Sweep colour", panel, true, top, stage.getSweepColour(), stage::showSweep);
        });

        Container ready = Widgets.card(setsPage, "Ready-made sets");
        Container readyRow = ready.addChild(Widgets.evenRow());
        for (BuiltInSet set : BuiltInSet.values()) {
            Button button = readyRow.addChild(Widgets.button(Icon.ARMCHAIR, set.getDisplayName(),
                    stage.getBuiltIn() == set ? StudioStyle.CHOSEN : StudioStyle.CHOICE));
            Widgets.wrap(button, Widgets.HALF_CARD_WIDTH);
            button.addClickCommands(source -> {
                stage.showBuiltIn(set);
                workspace.status(set.getDisplayName() + ": " + set.getDescription());
                showSets();
            });
        }

        Container yours = Widgets.card(setsPage, "Your 3D set");
        if (stage.getKind() == StageSet.Kind.FILE) {
            yours.addChild(Widgets.listRow(Icon.BOX, stage.getFile().getName(), true, () -> { }, () -> {
                stage.showNone();
                showSets();
            }));
        }
        Container yoursRow = yours.addChild(Widgets.evenRow());
        Button importSet = yoursRow.addChild(Widgets.button(Icon.UPLOAD, "Import\u2026", StudioStyle.BUTTON));
        Widgets.wrap(importSet, Widgets.HALF_CARD_WIDTH);
        importSet.addClickCommands(source -> workspace.files.openModel(this::importSet));
        Button none = yoursRow.addChild(Widgets.button(Icon.CLOSE, "No 3D set",
                stage.getKind() == StageSet.Kind.NONE ? StudioStyle.CHOSEN : StudioStyle.CHOICE));
        Widgets.wrap(none, Widgets.HALF_CARD_WIDTH);
        none.addClickCommands(source -> {
            stage.showNone();
            showSets();
        });

        setScrubbers.clear();
        if (stage.getKind() != StageSet.Kind.NONE) {
            Container place = Widgets.card(setsPage, "Place the set");
            setScrubbers.add(setScrubber(place, "Left / right", "%+.1f m", -StageSet.MAX_OFFSET,
                    StageSet.MAX_OFFSET, 0, 0.1, stage.getX()));
            setScrubbers.add(setScrubber(place, "Front / back", "%+.1f m", -StageSet.MAX_OFFSET,
                    StageSet.MAX_OFFSET, 0, 0.1, stage.getZ()));
            setScrubbers.add(setScrubber(place, "Turn", "%.0f\u00B0", -180, 180, 0, 5, stage.getTurn()));
            setScrubbers.add(setScrubber(place, "Scale", "%.2f\u00D7", StageSet.MIN_SCALE, StageSet.MAX_SCALE,
                    1, 0.05, stage.getScale()));
        }
    }

    private static Scrubber setScrubber(Container card, String name, String format, double min, double max,
                                        double defaultValue, double step, double current) {
        Scrubber scrubber = new Scrubber(card, name, format, min, max, defaultValue, step);
        scrubber.show(current);
        return scrubber;
    }

    // Runs on the engine thread (FileDialogs hands the file back with enqueue).
    private void importSet(File file) {
        try {
            workspace.stageSet.importFile(file);
            workspace.status("3D set: " + file.getName());
        } catch (IOException e) {
            workspace.status(e.getMessage());
        }
        showSets();
    }

    private Container buildLighting() {
        Container lighting = new Container();
        Container equipment = Widgets.card(lighting, "Add a light");
        Container grid = equipment.addChild(grid());
        for (Equipment each : Equipment.values()) {
            int index = each.ordinal();
            Button add = grid.addChild(Widgets.button(Widgets.iconFor(each), each.getDisplayName(), StudioStyle.BUTTON),
                    index / 2, index % 2);
            Widgets.wrap(add, Widgets.HALF_CARD_WIDTH);
            add.addClickCommands(source -> {
                StudioLight light = each.isReflector()
                        ? workspace.lights.add(each, 50f, 1f, 1.5f, 0f, false)   // fill side, opposite the default key
                        : workspace.lights.add(each, -45f, 3f, 4f, 0f, true);
                workspace.sceneChanged();
                workspace.select(light);
                workspace.status("Added a " + each.getDisplayName().toLowerCase());
            });
        }

        Container setups = Widgets.card(lighting, "Classic setups");
        Widgets.hint(setups, "Replaces the lights in the scene");
        for (LightingSetup setup : LightingSetup.values()) {
            Button apply = setups.addChild(Widgets.button(Icon.WAND, setup.getDisplayName(), StudioStyle.CHOICE));
            apply.addClickCommands(source -> {
                workspace.lights.apply(setup);
                workspace.sceneChanged();
                workspace.select(workspace.lights.getAll().get(0));
                workspace.status(setup.getDisplayName() + " lighting: " + setup.getDescription());
            });
        }
        return lighting;
    }

    private Container buildSettings() {
        Container settingsPage = new Container();

        Container quality = Widgets.card(settingsPage, "Quality");
        Quality[] qualities = Quality.values();
        String[] names = new String[qualities.length];
        for (int i = 0; i < qualities.length; i++) {
            names[i] = qualities[i].getDisplayName();
        }
        Widgets.options(Widgets.optionsTrack(quality), names, workspace.quality().ordinal(),
                index -> workspace.setQuality(qualities[index]));
        Widgets.hint(quality, "Shadow detail and edge smoothing.");
        Widgets.hint(quality, "Exports always use High.");

        Container window = Widgets.card(settingsPage, "Window");
        sizeChoice = window.addChild(grid());
        showSizes();
        Widgets.options(Widgets.optionsTrack(window), new String[] {"Window", "Full screen"},
                workspace.settings().isFullscreen() ? 1 : 0,
                index -> workspace.settings().setFullscreen(index == 1));
        Widgets.options(Widgets.optionsTrack(window), new String[] {"V-sync on", "V-sync off"},
                workspace.settings().isVSync() ? 0 : 1,
                index -> workspace.settings().setVSync(index == 0));
        Button apply = window.addChild(Widgets.button(Icon.MONITOR, "Apply window settings", StudioStyle.PRIMARY));
        apply.addClickCommands(source -> workspace.applyDisplay());
        Widgets.hint(window, "You can also drag the window's edges.");

        Container mouse = Widgets.card(settingsPage, "Right-drag in the view");
        Widgets.options(Widgets.optionsTrack(mouse), new String[] {"Look around", "Orbit selected"},
                workspace.isOrbitOn() ? 1 : 0, index -> workspace.setOrbitOn(index == 1));
        Widgets.hint(mouse, "Orbit circles the selected object;");
        Widgets.hint(mouse, "the wheel then moves closer or farther.");

        Container sidebar = Widgets.card(settingsPage, "Sidebar icons");
        Widgets.options(Widgets.optionsTrack(sidebar), new String[] {"Icons only", "With names"},
                workspace.areRailLabelsShown() ? 1 : 0, index -> workspace.setRailLabelsShown(index == 1));
        Widgets.hint(sidebar, "Names under the icons on both sides.");

        Container autosave = Widgets.card(settingsPage, "Autosave every");
        int[] minutes = Workspace.AUTOSAVE_MINUTES;
        String[] intervals = new String[minutes.length];
        int pickedInterval = 0;
        for (int i = 0; i < minutes.length; i++) {
            intervals[i] = minutes[i] + " min";
            if (minutes[i] == workspace.autosaveMinutes()) {
                pickedInterval = i;
            }
        }
        Widgets.options(Widgets.optionsTrack(autosave), intervals, pickedInterval,
                index -> workspace.setAutosaveMinutes(minutes[index]));
        Widgets.hint(autosave, "Turn it on with Autosave in the top bar.");
        Widgets.hint(autosave, "A new scene is autosaved once it has been saved.");

        Container extras = Widgets.card(settingsPage, "Frame rate counter");
        Widgets.options(Widgets.optionsTrack(extras), new String[] {"Hidden", "Shown"},
                workspace.isFrameRateShown() ? 1 : 0, index -> workspace.setFrameRateShown(index == 1));
        Widgets.hint(extras, "Shown at the right of the status bar.");
        return settingsPage;
    }

    // Picking a size only stores it; "Apply window settings" applies it.
    private void showSizes() {
        sizeChoice.clearChildren();
        List<int[]> sizes = SettingsStore.windowSizesThatFit();
        for (int i = 0; i < sizes.size(); i++) {
            int[] size = sizes.get(i);
            boolean current = size[0] == workspace.settings().getWidth() && size[1] == workspace.settings().getHeight();
            Button choose = sizeChoice.addChild(new Button(size[0] + " \u00D7 " + size[1],
                    current ? StudioStyle.CHOSEN : StudioStyle.CHOICE), i / 2, i % 2);
            Widgets.wrap(choose, Widgets.HALF_CARD_WIDTH);
            choose.addClickCommands(source -> {
                workspace.settings().setResolution(size[0], size[1]);
                showSizes();
            });
        }
    }

    // A grid where children are placed with (row, column).
    private static Container grid() {
        return new Container(new SpringGridLayout(Axis.Y, Axis.X, FillMode.Even, FillMode.Even));
    }
}
