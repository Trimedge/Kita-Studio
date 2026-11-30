package com.kitastudio.ui;

import com.jme3.math.ColorRGBA;
import com.jme3.math.Vector2f;
import com.jme3.texture.Texture;
import com.jme3.texture.Texture2D;
import com.jme3.texture.plugins.AWTLoader;
import com.kitastudio.camera.Quality;
import com.kitastudio.io.ImageImporter;
import com.kitastudio.io.ThemeLibrary;
import com.kitastudio.io.SettingsStore;
import com.kitastudio.io.LookData;
import com.kitastudio.io.PackData;
import com.kitastudio.io.PackLibrary;
import com.kitastudio.io.SceneData;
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
import com.simsilica.lemur.TextField;
import com.simsilica.lemur.GuiGlobals;
import com.simsilica.lemur.component.IconComponent;
import com.simsilica.lemur.component.SpringGridLayout;
import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.regex.Pattern;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import javax.swing.SwingUtilities;

/** The left dock: Objects, Backdrops, 3D sets, Lighting, Packs and Settings pages, opened from the icon rail. */
final class LibraryDock {

    private enum Page {
        OBJECTS("Objects", Icon.BOX),
        BACKDROPS("Backdrops", Icon.IMAGE),
        SETS("3D sets", Icon.ARMCHAIR),
        LIGHTING("Lighting", Icon.LIGHTBULB),
        PACKS("Packs", Icon.PACKAGE_PLUS),
        SETTINGS("Settings", Icon.SETTINGS);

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
    // The page itself is drawn by its own clipped view, so a tall page scrolls.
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
    private final List<Scrubber> setScrubbers = new java.util.ArrayList<>();
    private final PackLibrary packLibrary = PackLibrary.forUser();
    private List<PackData> packs = List.of();
    private final List<String> unreadablePacks = new ArrayList<>();
    private Container packsPage;
    // One pack at a time: they unpack on their own thread.
    private boolean addingPack;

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
        pages.put(Page.PACKS, buildPacks());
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
        Widgets.hint(builtIn, "Click to add one. You can add as many as you like.");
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
        Widgets.hint(yours, "glTF, GLB or OBJ files.");
        Widgets.hint(yours, "Textures in the same folder load too.");

        Container extras = Widgets.card(objects, "Text and cutouts");
        Container row = extras.addChild(Widgets.evenRow());
        Button text = row.addChild(Widgets.button(Icon.TYPE, "Add text", StudioStyle.BUTTON));
        Widgets.wrap(text, Widgets.HALF_CARD_WIDTH);
        text.addClickCommands(source -> propAdded(workspace.props.addText("Text", Props.DEFAULT_TEXT_COLOUR)));
        Button cutout = row.addChild(Widgets.button(Icon.SCISSORS, "Cutout\u2026", StudioStyle.BUTTON));
        Widgets.wrap(cutout, Widgets.HALF_CARD_WIDTH);
        cutout.addClickCommands(source -> workspace.files.openImage(this::importCutout));
        Widgets.hint(extras, "Change the words in the Scene tab on the right.");
        Widgets.hint(extras, "Cutouts are PNGs with a see-through background.");
        return objects;
    }

    // Runs on the engine thread (FileDialogs hands the file back with enqueue).
    private void importCutout(File file) {
        try {
            propAdded(workspace.props.addCutout(file, ImageImporter.load(file)));
        } catch (IOException e) {
            workspace.showError("Could not add the cutout", "Could not open " + file.getName() + ": "
                    + e.getMessage(), e);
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
            workspace.showError("Could not import the model", e.getMessage(), e);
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
            workspace.showError("Could not add the backdrop", "Could not open " + file.getName() + ": "
                    + e.getMessage(), e);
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
            workspace.showError("Could not import the 3D set", e.getMessage(), e);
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
        Widgets.hint(setups, "This replaces the lights already in the scene.");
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

    private Container buildPacks() {
        packsPage = new Container();
        readPacks();
        showPacks();
        return packsPage;
    }

    private void readPacks() {
        unreadablePacks.clear();
        packs = packLibrary.list(unreadablePacks);
    }

    private void showPacks() {
        packsPage.clearChildren();
        Container add = Widgets.card(packsPage, "Content packs");
        Button addPack = add.addChild(Widgets.button(Icon.PACKAGE_PLUS, addingPack ? "Adding\u2026" : "Add pack\u2026",
                StudioStyle.BUTTON));
        addPack.addClickCommands(source -> {
            if (!addingPack) {
                workspace.files.openPack(this::addPack);
            }
        });
        Button makePack = add.addChild(Widgets.button(Icon.WAND, "Make a pack\u2026", StudioStyle.CHOICE));
        makePack.addClickCommands(source -> openPackMaker());
        Widgets.hint(add, "Packs add models, backdrops, 3D sets, lighting setups and looks. They hold files only, "
                + "never programs.");
        if (!unreadablePacks.isEmpty()) {
            Widgets.hint(add, "Could not read: " + String.join(", ", unreadablePacks) + ". The log says why.");
        }
        for (PackData pack : packs) {
            showPack(pack);
        }
    }

    // The pack maker is a Swing window: it asks for the lights through enqueue, and is opened on Swing's thread.
    private void openPackMaker() {
        PackMaker.LightSource lights = reply -> workspace.getApplication().enqueue(() -> {
            List<SceneData.LightItem> items = SceneSession.lightItems(workspace.lights.captureAll());
            SwingUtilities.invokeLater(() -> reply.accept(items));
        });
        Runnable added = () -> workspace.getApplication().enqueue(() -> {
            readPacks();
            showPacks();
        });
        SwingUtilities.invokeLater(() -> PackMaker.open(lights, added));
        workspace.status("The pack maker opens in its own window.");
    }

    private void showPack(PackData pack) {
        Container card = Widgets.card(packsPage, pack.name);
        if (pack.author != null) {
            Widgets.hint(card, "By " + pack.author);
        }
        if (pack.description != null) {
            Widgets.hint(card, pack.description);
        }
        if (pack.isEmpty()) {
            Widgets.hint(card, "Nothing in this pack could be used.");
        }
        for (PackData.Item model : pack.models) {
            packButton(card, Icon.BOX, model.name, () -> addPackModel(model));
        }
        for (PackData.Item backdrop : pack.backdrops) {
            packButton(card, Icon.IMAGE, backdrop.name, () -> showPackBackdrop(backdrop));
        }
        for (PackData.Item set : pack.sets) {
            packButton(card, Icon.ARMCHAIR, set.name, () -> importSet(new File(set.file)));
        }
        for (PackData.Setup setup : pack.setups) {
            packButton(card, Icon.WAND, setup.name, () -> applyPackSetup(setup));
        }
        for (LookData look : pack.looks) {
            packButton(card, Icon.SPARKLES, look.name, () -> workspace.useLook(look));
        }
        Button remove = card.addChild(Widgets.button(Icon.TRASH, "Remove pack\u2026", StudioStyle.CHOICE));
        remove.addClickCommands(source -> askRemovePack(pack));
    }

    private static void packButton(Container card, Icon icon, String name, Runnable onClick) {
        Button button = card.addChild(Widgets.button(icon, name, StudioStyle.CHOICE));
        Widgets.shorten(button, Widgets.CARD_TEXT_WIDTH);
        button.addClickCommands(source -> onClick.run());
    }

    // Engine thread; the unpacking runs on its own thread so a big pack does not freeze the studio.
    private void addPack(File file) {
        addingPack = true;
        showPacks();
        workspace.status("Adding the pack " + file.getName() + "\u2026");
        Thread worker = new Thread(() -> {
            PackData added = null;
            IOException failure = null;
            try {
                added = packLibrary.install(file);
            } catch (IOException e) {
                failure = e;
            }
            PackData pack = added;
            IOException error = failure;
            workspace.getApplication().enqueue(() -> packAdded(file, pack, error));
        }, "PackInstall");
        worker.start();
    }

    private void packAdded(File file, PackData pack, IOException error) {
        addingPack = false;
        readPacks();
        showPacks();
        if (error != null) {
            workspace.showError("Could not add the pack", "Could not add " + file.getName() + ": "
                    + error.getMessage(), error);
            return;
        }
        workspace.status("Added the pack \u201C" + pack.name + "\u201D"
                + (pack.isEmpty() ? ", but nothing in it could be used" : ""));
    }

    private void addPackModel(PackData.Item model) {
        try {
            propAdded(workspace.props.importFile(new File(model.file)));
        } catch (IOException e) {
            workspace.showError("Could not add the model", e.getMessage(), e);
        }
    }

    // Shown again rather than added twice to Your pictures.
    private void showPackBackdrop(PackData.Item backdrop) {
        File file = new File(backdrop.file);
        for (BackdropImage image : workspace.backdrop.getImported()) {
            if (image.getFile().equals(file)) {
                workspace.backdrop.show(image);
                showBackdrops();
                workspace.status("Backdrop: " + backdrop.name);
                return;
            }
        }
        importBackdrop(file);
    }

    private void applyPackSetup(PackData.Setup setup) {
        List<String> problems = new ArrayList<>();
        workspace.lights.replaceAll(SceneSession.lightSettings(setup.lights, problems));
        workspace.sceneChanged();
        workspace.select(workspace.lights.getAll().isEmpty() ? null : workspace.lights.getAll().get(0));
        workspace.status(setup.name + " lighting" + (setup.description == null ? "" : ": " + setup.description)
                + (problems.isEmpty() ? "" : "; left out: " + String.join(", ", problems)));
    }

    private void askRemovePack(PackData pack) {
        if (packInUse(pack)) {
            workspace.status("\u201C" + pack.name + "\u201D is in use: take its models, pictures, set and LUTs "
                    + "out of this scene first");
            return;
        }
        float width = 420f;
        Container[] dialog = new Container[1];
        dialog[0] = Widgets.showDialog("Remove \u201C" + pack.name + "\u201D?", width, box -> {
            Label question = box.addChild(new Label("Its models, backdrops, sets, lighting setups and looks leave "
                    + "the library. Scenes you saved keep their own copies.", StudioStyle.HINT));
            question.setMaxWidth(width - 2 * Widgets.DIALOG_PADDING);
            Button cancel = Widgets.button(Icon.CLOSE, "Cancel", StudioStyle.CHOICE);
            cancel.addClickCommands(source -> GuiGlobals.getInstance().getPopupState().closePopup(dialog[0]));
            Button remove = Widgets.button(Icon.TRASH, "Remove", StudioStyle.PRIMARY);
            remove.addClickCommands(source -> {
                GuiGlobals.getInstance().getPopupState().closePopup(dialog[0]);
                removePack(pack);
            });
            Widgets.buttonRow(box, width, cancel, remove);
        });
    }

    // Saving copies every file the scene uses, so none may vanish while it is open.
    private boolean packInUse(PackData pack) {
        SceneData scene = SceneSession.capture(workspace);
        List<String> files = new ArrayList<>();
        for (SceneData.Item item : scene.objects) {
            files.add(item.file);
        }
        for (SceneData.LayerItem layer : scene.layers) {
            files.add(layer.lut);
        }
        files.add(scene.setFile);
        for (BackdropImage image : workspace.backdrop.getImported()) {
            files.add(image.getFile().getPath());
        }
        for (String file : files) {
            if (file != null && !file.isEmpty() && PackLibrary.contains(pack, new File(file))) {
                return true;
            }
        }
        return false;
    }

    private void removePack(PackData pack) {
        try {
            packLibrary.remove(pack);
            workspace.status("Removed the pack \u201C" + pack.name + "\u201D");
        } catch (IOException e) {
            workspace.showError("Could not remove the pack", "Could not remove " + pack.name + ": "
                    + e.getMessage(), e);
        }
        readPacks();
        showPacks();
    }

    private Container themeOptions;
    private ScrollingList themeList;
    private static final Pattern THEME_COLOUR = Pattern.compile("#[0-9A-Fa-f]{6}");

    private Container buildSettings() {
        Container settingsPage = new Container();

        Container theme = Widgets.card(settingsPage, "Theme");
        themeOptions = Widgets.optionsTrack(theme);
        showThemeChoices();
        Widgets.hint(theme, "Light, Dark and Black come with the program. Themes you make are saved on this computer.");
        themeList = new ScrollingList(theme, 4);
        showSavedThemes();
        Button makeTheme = theme.addChild(Widgets.button(Icon.PALETTE, "New theme\u2026", StudioStyle.CHOICE));
        makeTheme.addClickCommands(source -> themeDialog(false));
        Button editTheme = theme.addChild(Widgets.button(Icon.PALETTE, "Edit theme\u2026", StudioStyle.CHOICE));
        editTheme.addClickCommands(source -> themeDialog(true));

        Container quality = Widgets.card(settingsPage, "Quality");
        Quality[] qualities = Quality.values();
        String[] names = new String[qualities.length];
        for (int i = 0; i < qualities.length; i++) {
            names[i] = qualities[i].getDisplayName();
        }
        Widgets.options(Widgets.optionsTrack(quality), names, workspace.quality().ordinal(),
                index -> workspace.setQuality(qualities[index]));
        Widgets.options(Widgets.optionsTrack(quality), new String[] {"Shadows on", "Shadows off"},
                workspace.areShadowsOn() ? 0 : 1, index -> workspace.setShadowsOn(index == 0));
        Widgets.hint(quality, "Controls shadow detail and smooth edges.");
        Widgets.hint(quality, "Turning shadows off is fastest on laptops.");
        Widgets.hint(quality, "Exports always use High, with shadows.");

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
        Widgets.hint(mouse, "With Orbit on, right-drag circles the selected");
        Widgets.hint(mouse, "object and the wheel moves you closer or farther.");

        Container sidebar = Widgets.card(settingsPage, "Sidebar icons");
        Widgets.options(Widgets.optionsTrack(sidebar), new String[] {"Icons only", "With names"},
                workspace.areRailLabelsShown() ? 1 : 0, index -> workspace.setRailLabelsShown(index == 1));
        Widgets.hint(sidebar, "Show names under the icons on both sides.");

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
        Widgets.hint(autosave, "Turn it on with the Autosave button in the top bar.");
        Widgets.hint(autosave, "New scenes are autosaved after you save them once.");

        Container tray = Widgets.card(settingsPage, "Tray mode");
        if (TrayMode.isSupported()) {
            Widgets.options(Widgets.optionsTrack(tray), new String[] {"Off", "On"},
                    workspace.isTrayOn() ? 1 : 0, index -> workspace.setTrayOn(index == 1));
            Widgets.hint(tray, "Closing or minimising the window hides it in the");
            Widgets.hint(tray, "tray. The tray icon can take a photo of the shot.");
            Widgets.hint(tray, "Photos go to Pictures/KitaStudio and the clipboard.");
        } else {
            Widgets.hint(tray, "Not available on this computer.");
        }

        Container extras = Widgets.card(settingsPage, "Frame rate counter");
        Widgets.options(Widgets.optionsTrack(extras), new String[] {"Hidden", "Shown"},
                workspace.isFrameRateShown() ? 1 : 0, index -> workspace.setFrameRateShown(index == 1));
        Widgets.hint(extras, "Appears at the right end of the status bar.");
        return settingsPage;
    }

    private void showThemeChoices() {
        String active = AppTheme.currentId();
        int picked = switch (active) {
            case "light" -> 0;
            case "dark" -> 1;
            case "black" -> 2;
            default -> -1;
        };
        Widgets.options(themeOptions, new String[] {"Light", "Dark", "Black"}, picked, index -> {
            AppTheme.useBuiltin(new String[] {"light", "dark", "black"}[index]);
            workspace.applyTheme();
            showSavedThemes();
        });
    }

    private void showSavedThemes() {
        List<ThemePalette> saved = ThemeLibrary.forUser().list();
        String active = AppTheme.currentId();
        themeList.show(saved.size(), index -> {
            ThemePalette theme = saved.get(index);
            return Widgets.listRow(Icon.PALETTE, theme.name, theme.id.equals(active), () -> {
                AppTheme.useCustom(theme);
                workspace.applyTheme();
                showThemeChoices();
                showSavedThemes();
            }, () -> deleteTheme(theme));
        });
    }

    private void deleteTheme(ThemePalette theme) {
        try {
            ThemeLibrary.forUser().delete(theme.name);
            if (theme.id.equals(AppTheme.currentId())) {
                AppTheme.useBuiltin("light");
                workspace.applyTheme();
            }
        } catch (IOException e) {
            workspace.showError("Could not delete the theme", "Could not delete " + theme.name + ": "
                    + e.getMessage(), e);
        }
        showThemeChoices();
        showSavedThemes();
    }

    private void themeDialog(boolean edit) {
        if (edit && ThemePalette.builtin(AppTheme.currentId()) != null) {
            workspace.status("Pick one of your themes to edit it");
            return;
        }
        ThemePalette current = AppTheme.current();
        String previousName = edit ? current.name : null;
        String previousId = edit ? current.id : null;
        Widgets.showDialog(edit ? "Edit theme" : "New theme", 340, box -> {
            TextField name = NotesPage.field(box, "Name", 1);
            name.setText(edit ? current.name : "My theme");
            TextField canvas = NotesPage.field(box, "Canvas", 1);
            TextField cards = NotesPage.field(box, "Cards", 1);
            TextField text = NotesPage.field(box, "Text", 1);
            TextField muted = NotesPage.field(box, "Muted", 1);
            TextField buttons = NotesPage.field(box, "Buttons", 1);
            TextField accent = NotesPage.field(box, "Accent", 1);
            canvas.setText(ThemePalette.hex(current.canvas));
            cards.setText(ThemePalette.hex(current.surface));
            text.setText(ThemePalette.hex(current.ink));
            muted.setText(ThemePalette.hex(current.muted));
            buttons.setText(ThemePalette.hex(current.soft));
            accent.setText(ThemePalette.hex(current.accent));
            Widgets.hint(box, "Colours look like #B154F9.");
            Button cancel = Widgets.button(Icon.CLOSE, "Cancel", StudioStyle.CHOICE);
            Button save = Widgets.button(Icon.PALETTE, "Save", StudioStyle.PRIMARY);
            Widgets.buttonRow(box, 340, cancel, save);
            cancel.addClickCommands(source -> GuiGlobals.getInstance().getPopupState().closePopup(box));
            save.addClickCommands(source -> saveTheme(box, name, canvas, cards, text, muted, buttons, accent,
                    previousName, previousId));
        });
    }

    private void saveTheme(Container dialog, TextField name, TextField canvas, TextField cards, TextField text,
                           TextField muted, TextField buttons, TextField accent, String previousName,
                           String previousId) {
        String cleaned = name.getText().strip();
        if (cleaned.isEmpty()) {
            workspace.status("A theme needs a name");
            return;
        }
        if (cleaned.equalsIgnoreCase("Light") || cleaned.equalsIgnoreCase("Dark")
                || cleaned.equalsIgnoreCase("Black")) {
            workspace.status("Light, Dark and Black are built in");
            return;
        }
        if (!THEME_COLOUR.matcher(canvas.getText().strip()).matches()
                || !THEME_COLOUR.matcher(cards.getText().strip()).matches()
                || !THEME_COLOUR.matcher(text.getText().strip()).matches()
                || !THEME_COLOUR.matcher(muted.getText().strip()).matches()
                || !THEME_COLOUR.matcher(buttons.getText().strip()).matches()
                || !THEME_COLOUR.matcher(accent.getText().strip()).matches()) {
            workspace.status("Colours look like #B154F9");
            return;
        }
        ThemePalette theme = ThemePalette.custom(cleaned, Integer.parseInt(canvas.getText().strip().substring(1), 16),
                Integer.parseInt(cards.getText().strip().substring(1), 16),
                Integer.parseInt(text.getText().strip().substring(1), 16),
                Integer.parseInt(muted.getText().strip().substring(1), 16),
                Integer.parseInt(buttons.getText().strip().substring(1), 16),
                Integer.parseInt(accent.getText().strip().substring(1), 16));
        try {
            ThemeLibrary library = ThemeLibrary.forUser();
            library.save(theme);
            if (previousId != null && !previousId.equals(theme.id)) {
                library.delete(previousName);
            }
            AppTheme.useCustom(theme);
            workspace.applyTheme();
            GuiGlobals.getInstance().getPopupState().closePopup(dialog);
            showThemeChoices();
            showSavedThemes();
        } catch (IOException e) {
            workspace.showError("Could not save the theme", e.getMessage(), e);
        }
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

    private static Container grid() {
        return new Container(new SpringGridLayout(Axis.Y, Axis.X, FillMode.Even, FillMode.Even));
    }
}
