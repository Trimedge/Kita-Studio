package com.kitastudio.ui;

import com.jme3.math.Quaternion;
import com.jme3.math.ColorRGBA;
import com.jme3.math.Vector3f;
import com.kitastudio.camera.AspectRatio;
import com.kitastudio.camera.ColourFilter;
import com.kitastudio.camera.CompositionGuide;
import com.kitastudio.camera.Effect;
import com.kitastudio.camera.EffectLayer;
import com.kitastudio.camera.SavedView;
import com.kitastudio.camera.ToneControl;
import com.kitastudio.io.ImageImporter;
import com.kitastudio.io.LookData;
import com.kitastudio.io.SceneData;
import com.kitastudio.lights.Equipment;
import com.kitastudio.lights.LightSettings;
import com.kitastudio.lights.ReflectorSurface;
import com.kitastudio.lights.StudioLight;
import com.kitastudio.scene.BackdropImage;
import com.kitastudio.scene.BuiltInModel;
import com.kitastudio.scene.BuiltInSet;
import com.kitastudio.scene.PremadeBackdrop;
import com.kitastudio.scene.Prop;
import com.kitastudio.scene.SceneNotes;
import com.kitastudio.scene.StageSet;
import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/** Converts between the studio and {@link SceneData}, using only the parts' own methods (AGENTS.md rule 1). */
final class SceneSession {

    private SceneSession() {
    }

    /** A fresh studio: the bust in the middle and one softbox front-left, nothing else. */
    static SceneData fresh() {
        SceneData scene = new SceneData();
        // An unturned camera would look away from the set, along +Z.
        Quaternion facing = new Quaternion();
        facing.lookAt(new Vector3f(0, 1, 0).subtractLocal(0, 2, 9), Vector3f.UNIT_Y);
        scene.position = new float[] {0, 2, 9};
        scene.rotation = new float[] {facing.getX(), facing.getY(), facing.getZ(), facing.getW()};
        SceneData.Item bust = new SceneData.Item();
        bust.builtIn = BuiltInModel.MARBLE_BUST.name();
        bust.size = 1.8f;
        scene.objects.add(bust);
        SceneData.LightItem softbox = new SceneData.LightItem();
        softbox.equipment = Equipment.SOFTBOX.name();
        softbox.shadows = true;
        softbox.angle = -45;
        softbox.height = 3.5f;
        softbox.distance = 4;
        softbox.kelvin = 5500;
        softbox.size = Equipment.SOFTBOX.getDefaultSize();
        scene.lights.add(softbox);
        return scene;
    }

    static SceneData capture(Workspace workspace) {
        SceneData scene = new SceneData();
        Vector3f position = workspace.camera.getPosition();
        Quaternion rotation = workspace.camera.getRotation();
        scene.position = new float[] {position.x, position.y, position.z};
        scene.rotation = new float[] {rotation.getX(), rotation.getY(), rotation.getZ(), rotation.getW()};
        scene.focalLength = workspace.camera.getFocalLength();
        scene.aperture = workspace.camera.getAperture();
        scene.focusDistance = workspace.camera.getFocusDistance();
        scene.locked = workspace.camera.isLocked();
        scene.exposure = workspace.post.getExposure();
        scene.whiteBalance = workspace.post.getWhiteBalance();
        scene.contrast = workspace.post.getTone(ToneControl.CONTRAST);
        scene.highlights = workspace.post.getTone(ToneControl.HIGHLIGHTS);
        scene.shadows = workspace.post.getTone(ToneControl.SHADOWS);
        scene.whites = workspace.post.getTone(ToneControl.WHITES);
        scene.blacks = workspace.post.getTone(ToneControl.BLACKS);
        AspectRatio aspect = workspace.aspect();
        scene.aspect = aspect.getId();
        scene.aspectWidth = aspect.getWidth();
        scene.aspectHeight = aspect.getHeight();
        scene.guide = workspace.guide() == null ? "NONE" : workspace.guide().name();
        scene.guideTurn = workspace.guideTurn();

        PremadeBackdrop premade = workspace.backdrop.getShownPremade();
        BackdropImage picture = workspace.backdrop.getShownImported();
        scene.premadeBackdrop = premade == null ? null : premade.name();
        scene.backdropFile = picture == null ? null : picture.getFile().getAbsolutePath();
        scene.floor = workspace.floor.isVisible();
        StageSet stage = workspace.stageSet;
        scene.setKind = stage.getKind().name();
        scene.setName = stage.getBuiltIn() == null ? null : stage.getBuiltIn().name();
        ColorRGBA sweep = stage.getSweepColour();
        scene.setColour = new float[] {sweep.r, sweep.g, sweep.b};
        scene.setFile = stage.getFile() == null ? null : stage.getFile().getAbsolutePath();
        scene.setX = stage.getX();
        scene.setZ = stage.getZ();
        scene.setTurn = stage.getTurn();
        scene.setScale = stage.getScale();

        for (Prop prop : workspace.props.getAll()) {
            SceneData.Item item = new SceneData.Item();
            item.kind = prop.getKind().name();
            item.builtIn = prop.getBuiltIn() == null ? null : prop.getBuiltIn().name();
            item.file = prop.getFile() == null ? null : prop.getFile().getAbsolutePath();
            item.text = prop.getText();
            ColorRGBA colour = prop.getColour();
            item.colour = new float[] {colour.r, colour.g, colour.b};
            item.x = prop.getX();
            item.y = prop.getY();
            item.z = prop.getZ();
            item.turn = prop.getTurn();
            item.size = prop.getSize();
            item.locked = prop.isLocked();
            scene.objects.add(item);
        }
        scene.lights.addAll(lightItems(workspace.sharedLights != null
                ? workspace.sharedLights : workspace.lights.captureAll()));
        scene.layers.addAll(captureLayers(workspace));
        for (SavedView view : workspace.views.getAll()) {
            SceneData.ViewItem item = new SceneData.ViewItem();
            item.name = view.getName();
            Vector3f where = view.getPosition();
            Quaternion facing = view.getRotation();
            item.position = new float[] {where.x, where.y, where.z};
            item.rotation = new float[] {facing.getX(), facing.getY(), facing.getZ(), facing.getW()};
            item.focalLength = view.getFocalLength();
            item.aspect = view.getAspect().getId();
            item.aspectWidth = view.getAspect().getWidth();
            item.aspectHeight = view.getAspect().getHeight();
            // The open tab's own lights are the ones shown; its saved copy may be behind.
            if (view == workspace.openCamera() && workspace.sharedLights != null) {
                item.lights = lightItems(workspace.lights.captureAll());
            } else if (view.getLights() != null) {
                item.lights = lightItems(view.getLights());
            }
            scene.views.add(item);
        }
        SceneNotes notes = workspace.notes;
        scene.title = notes.getTitle();
        scene.photographer = notes.getPhotographer();
        scene.copyright = notes.getCopyright();
        scene.description = notes.getDescription();
        for (SceneNotes.Comment comment : notes.getComments()) {
            SceneData.CommentItem item = new SceneData.CommentItem();
            item.authorId = comment.authorId();
            item.author = comment.author();
            item.email = comment.email();
            item.written = comment.written();
            item.text = comment.text();
            scene.comments.add(item);
        }
        return scene;
    }

    static LookData captureLook(Workspace workspace, String name) {
        LookData look = new LookData();
        look.name = name;
        look.contrast = workspace.post.getTone(ToneControl.CONTRAST);
        look.highlights = workspace.post.getTone(ToneControl.HIGHLIGHTS);
        look.shadows = workspace.post.getTone(ToneControl.SHADOWS);
        look.whites = workspace.post.getTone(ToneControl.WHITES);
        look.blacks = workspace.post.getTone(ToneControl.BLACKS);
        look.layers.addAll(captureLayers(workspace));
        return look;
    }

    /** Replaces the tone and every layer; returns what could not be restored. */
    static List<String> applyLook(Workspace workspace, LookData look) {
        List<String> problems = new ArrayList<>();
        workspace.post.setTone(ToneControl.CONTRAST, look.contrast);
        workspace.post.setTone(ToneControl.HIGHLIGHTS, look.highlights);
        workspace.post.setTone(ToneControl.SHADOWS, look.shadows);
        workspace.post.setTone(ToneControl.WHITES, look.whites);
        workspace.post.setTone(ToneControl.BLACKS, look.blacks);
        applyLayers(workspace, look.layers, problems);
        return problems;
    }

    // Bottom layer first, the order they are applied in.
    private static List<SceneData.LayerItem> captureLayers(Workspace workspace) {
        List<SceneData.LayerItem> items = new ArrayList<>();
        for (EffectLayer layer : workspace.post.getLayers()) {
            SceneData.LayerItem item = new SceneData.LayerItem();
            item.effect = layer.getEffect() == null ? "" : layer.getEffect().name();
            item.colourFilter = layer.isColourFilter() ? layer.getColourFilter().name() : "";
            item.lut = layer.isLut() ? layer.getLut().getFile().getAbsolutePath() : null;
            item.visible = layer.isVisible();
            item.strength = layer.getStrength();
            item.settings = new float[layer.getSettingCount()];
            for (int i = 0; i < item.settings.length; i++) {
                item.settings[i] = layer.getSetting(i);
            }
            if (layer.isColourFilter()) {
                ColorRGBA colour = layer.getFilterColour();
                item.colour = new float[] {colour.r, colour.g, colour.b};
            }
            items.add(item);
        }
        return items;
    }

    private static void applyLayers(Workspace workspace, List<SceneData.LayerItem> items, List<String> problems) {
        workspace.post.clearLayers();
        for (SceneData.LayerItem item : items) {
            EffectLayer layer = null;
            if (item.lut != null) {
                layer = lutLayer(workspace, item.lut, problems);
            } else if (!item.colourFilter.isEmpty()) {
                ColourFilter colourFilter = enumValue(ColourFilter.class, item.colourFilter, problems);
                layer = colourFilter == null ? null : workspace.post.addColourFilter(colourFilter);
                if (colourFilter == ColourFilter.CUSTOM) {
                    workspace.post.setCustomColour(layer,
                            new ColorRGBA(item.colour[0], item.colour[1], item.colour[2], 1f));
                }
            } else {
                Effect effect = enumValue(Effect.class, item.effect, problems);
                layer = effect == null ? null : workspace.post.addEffect(effect);
            }
            if (layer != null) {
                workspace.post.setStrength(layer, item.strength);
                // Older scenes have fewer settings (or none); the rest keep their defaults.
                for (int i = 0; i < Math.min(item.settings.length, layer.getSettingCount()); i++) {
                    workspace.post.setSetting(layer, i, item.settings[i]);
                }
                workspace.post.setVisible(layer, item.visible);
            }
        }
    }

    // Empty: the scene file's copy was missing or unsafe.
    private static EffectLayer lutLayer(Workspace workspace, String path, List<String> problems) {
        if (path.isEmpty()) {
            problems.add("a LUT");
            return null;
        }
        try {
            return workspace.post.addLut(workspace.loadLut(new File(path)));
        } catch (IOException e) {
            problems.add("LUT " + new File(path).getName());
            return null;
        }
    }

    /** Replaces the studio's contents; anything that cannot be restored is skipped and listed in the result. */
    static List<String> apply(Workspace workspace, SceneData scene) {
        List<String> problems = new ArrayList<>();
        applyProps(workspace, scene, problems);
        applyLights(workspace, scene.lights, problems);

        workspace.backdrop.clear();
        if (scene.premadeBackdrop != null) {
            PremadeBackdrop premade = enumValue(PremadeBackdrop.class, scene.premadeBackdrop, problems);
            if (premade != null) {
                workspace.backdrop.show(premade);
            }
        } else if (scene.backdropFile != null) {
            File file = new File(scene.backdropFile);
            try {
                workspace.backdrop.add(file, ImageImporter.load(file));
            } catch (IOException e) {
                problems.add("backdrop " + file.getName());
            }
        }
        workspace.floor.setVisible(scene.floor);
        applySet(workspace, scene, problems);

        workspace.camera.setPose(
                new Vector3f(scene.position[0], scene.position[1], scene.position[2]),
                new Quaternion(scene.rotation[0], scene.rotation[1], scene.rotation[2], scene.rotation[3]));
        applySettings(workspace, scene, problems);
        applyNotes(workspace, scene);
        return problems;
    }

    /** For undo/redo: the camera stays put and only differing parts are rebuilt. */
    static List<String> restore(Workspace workspace, SceneData scene) {
        List<String> problems = new ArrayList<>();
        if (sameProps(workspace.props.getAll(), scene.objects)) {
            for (int i = 0; i < scene.objects.size(); i++) {
                Prop prop = workspace.props.getAll().get(i);
                SceneData.Item item = scene.objects.get(i);
                if (prop.getKind() == Prop.Kind.TEXT) {
                    workspace.props.setText(prop, item.text == null ? "Text" : item.text);
                    workspace.props.setColour(prop, new ColorRGBA(item.colour[0], item.colour[1], item.colour[2], 1f));
                }
                workspace.props.setPlacement(prop, item.x, item.y, item.z, item.turn, item.size);
                workspace.props.setLocked(prop, item.locked);
            }
        } else {
            applyProps(workspace, scene, problems);
        }

        // The open tab may show its own lights; the shared ones are then kept aside.
        SavedView open = workspace.openCamera();
        List<SceneData.LightItem> shown = scene.lights;
        for (SceneData.ViewItem view : scene.views) {
            if (open != null && open.getName().equals(view.name) && view.lights != null) {
                shown = view.lights;
            }
        }
        workspace.sharedLights = shown == scene.lights ? null : lightSettings(scene.lights, problems);
        List<LightSettings> wanted = lightSettings(shown, problems);
        if (sameLights(workspace.lights.getAll(), wanted)) {
            for (int i = 0; i < wanted.size(); i++) {
                workspace.lights.setAll(workspace.lights.getAll().get(i), wanted.get(i));
            }
        } else {
            workspace.lights.replaceAll(wanted);
        }

        restoreBackdrop(workspace, scene, problems);
        workspace.floor.setVisible(scene.floor);
        StageSet stage = workspace.stageSet;
        File setFile = stage.getFile();
        ColorRGBA sweep = stage.getSweepColour();
        boolean sameSet = stage.getKind().name().equals(scene.setKind)
                && Objects.equals(stage.getBuiltIn() == null ? null : stage.getBuiltIn().name(), scene.setName)
                && Objects.equals(setFile == null ? null : setFile.getAbsolutePath(), scene.setFile)
                && (!"SWEEP".equals(scene.setKind) || near(sweep.r, scene.setColour[0])
                        && near(sweep.g, scene.setColour[1]) && near(sweep.b, scene.setColour[2]));
        if (!sameSet) {
            applySet(workspace, scene, problems);
        } else if (stage.getKind() != StageSet.Kind.NONE) {
            stage.setPlacement(scene.setX, scene.setZ, scene.setTurn, scene.setScale);
        }

        applySettings(workspace, scene, problems);
        applyNotes(workspace, scene);
        return problems;
    }

    private static void applyNotes(Workspace workspace, SceneData scene) {
        SceneNotes notes = workspace.notes;
        notes.setTitle(scene.title);
        notes.setPhotographer(scene.photographer);
        notes.setCopyright(scene.copyright);
        notes.setDescription(scene.description);
        List<SceneNotes.Comment> comments = new ArrayList<>();
        for (SceneData.CommentItem item : scene.comments) {
            comments.add(new SceneNotes.Comment(item.authorId == null ? "" : item.authorId,
                    item.author == null ? "" : item.author, item.email == null ? "" : item.email,
                    item.written == null ? "" : item.written, item.text));
        }
        notes.setComments(comments);
    }

    // Snapshots keep four decimals, so compare colours with a little room.
    private static boolean near(float a, float b) {
        return Math.abs(a - b) < 0.001f;
    }

    private static void applyProps(Workspace workspace, SceneData scene, List<String> problems) {
        workspace.props.clear();
        for (SceneData.Item item : scene.objects) {
            Prop prop = addProp(workspace, item, problems);
            if (prop != null) {
                workspace.props.setPlacement(prop, item.x, item.y, item.z, item.turn, item.size);
                workspace.props.setLocked(prop, item.locked);
            }
        }
    }

    private static void applyLights(Workspace workspace, List<SceneData.LightItem> items, List<String> problems) {
        workspace.lights.replaceAll(lightSettings(items, problems));
    }

    private static List<SceneData.LightItem> lightItems(List<LightSettings> lights) {
        List<SceneData.LightItem> items = new ArrayList<>(lights.size());
        for (LightSettings light : lights) {
            SceneData.LightItem item = new SceneData.LightItem();
            item.equipment = light.equipment().name();
            item.shadows = light.castsShadows();
            item.angle = light.angle();
            item.height = light.height();
            item.distance = light.distance();
            item.stops = light.stops();
            item.kelvin = light.kelvin();
            item.size = light.size();
            item.surface = light.equipment().isReflector() ? light.surface().name() : null;
            item.locked = light.locked();
            items.add(item);
        }
        return items;
    }

    // Unknown equipment is left out. Older scenes and lights have no surface; a reflector then stays White.
    private static List<LightSettings> lightSettings(List<SceneData.LightItem> items, List<String> problems) {
        List<LightSettings> lights = new ArrayList<>(items.size());
        for (SceneData.LightItem item : items) {
            Equipment equipment = enumValue(Equipment.class, item.equipment, problems);
            if (equipment == null) {
                continue;
            }
            ReflectorSurface surface = ReflectorSurface.WHITE;
            if (equipment.isReflector() && item.surface != null) {
                ReflectorSurface read = enumValue(ReflectorSurface.class, item.surface, problems);
                surface = read == null ? ReflectorSurface.WHITE : read;
            }
            lights.add(new LightSettings(equipment, item.shadows, item.angle, item.height, item.distance,
                    item.stops, item.kelvin, item.size, surface, item.locked));
        }
        return lights;
    }

    private static boolean sameProps(List<Prop> props, List<SceneData.Item> items) {
        if (props.size() != items.size()) {
            return false;
        }
        for (int i = 0; i < items.size(); i++) {
            Prop prop = props.get(i);
            SceneData.Item item = items.get(i);
            if (!prop.getKind().name().equals(item.kind)
                    || !Objects.equals(prop.getBuiltIn() == null ? null : prop.getBuiltIn().name(), item.builtIn)
                    || !Objects.equals(prop.getFile() == null ? null : prop.getFile().getAbsolutePath(), item.file)) {
                return false;
            }
        }
        return true;
    }

    // Shadow setting included: it is fixed when a light is made.
    private static boolean sameLights(List<StudioLight> lights, List<LightSettings> settings) {
        if (lights.size() != settings.size()) {
            return false;
        }
        for (int i = 0; i < settings.size(); i++) {
            StudioLight light = lights.get(i);
            LightSettings wanted = settings.get(i);
            if (light.getEquipment() != wanted.equipment() || light.castsShadows() != wanted.castsShadows()) {
                return false;
            }
        }
        return true;
    }

    // Unlike opening a scene, imported backdrops stay in the library; only the one shown changes.
    private static void restoreBackdrop(Workspace workspace, SceneData scene, List<String> problems) {
        if (scene.premadeBackdrop != null) {
            PremadeBackdrop premade = enumValue(PremadeBackdrop.class, scene.premadeBackdrop, problems);
            if (premade != null && !workspace.backdrop.isShowing(premade)) {
                workspace.backdrop.show(premade);
            }
            return;
        }
        if (scene.backdropFile == null) {
            workspace.backdrop.showNone();
            return;
        }
        for (BackdropImage image : workspace.backdrop.getImported()) {
            if (image.getFile().getAbsolutePath().equals(scene.backdropFile)) {
                workspace.backdrop.show(image);
                return;
            }
        }
        File file = new File(scene.backdropFile);
        try {
            workspace.backdrop.add(file, ImageImporter.load(file));
        } catch (IOException e) {
            problems.add("backdrop " + file.getName());
        }
    }

    private static void applySettings(Workspace workspace, SceneData scene, List<String> problems) {
        workspace.camera.setFocalLength(scene.focalLength);
        workspace.camera.setAperture(scene.aperture);
        workspace.camera.setFocusDistance(scene.focusDistance);
        workspace.camera.setLocked(scene.locked);
        workspace.post.setExposure(scene.exposure);
        workspace.post.setWhiteBalance(scene.whiteBalance);
        workspace.post.setTone(ToneControl.CONTRAST, scene.contrast);
        workspace.post.setTone(ToneControl.HIGHLIGHTS, scene.highlights);
        workspace.post.setTone(ToneControl.SHADOWS, scene.shadows);
        workspace.post.setTone(ToneControl.WHITES, scene.whites);
        workspace.post.setTone(ToneControl.BLACKS, scene.blacks);
        applyLayers(workspace, scene.layers, problems);
        workspace.setFraming(aspectFrom(scene.aspect, scene.aspectWidth, scene.aspectHeight, problems),
                CompositionGuide.fromId(scene.guide), scene.guideTurn);

        workspace.views.clear();
        for (SceneData.ViewItem item : scene.views) {
            String name = item.name == null ? workspace.views.nextName() : item.name;
            workspace.views.add(new SavedView(name, new Vector3f(item.position[0], item.position[1], item.position[2]),
                    new Quaternion(item.rotation[0], item.rotation[1], item.rotation[2], item.rotation[3]),
                    item.focalLength, aspectFrom(item.aspect, item.aspectWidth, item.aspectHeight, problems),
                    item.lights == null ? null : lightSettings(item.lights, problems)));
        }
    }

    private static AspectRatio aspectFrom(String id, float width, float height, List<String> problems) {
        if (AspectRatio.CUSTOM_ID.equals(id)) {
            if (AspectRatio.checkCustom(width, height) == null) {
                return AspectRatio.custom(width, height);
            }
        } else {
            AspectRatio preset = AspectRatio.preset(id);
            if (preset != null) {
                return preset;
            }
        }
        problems.add("AspectRatio " + id);
        return AspectRatio.FREE;
    }

    private static Prop addProp(Workspace workspace, SceneData.Item item, List<String> problems) {
        if ("TEXT".equals(item.kind)) {
            return workspace.props.addText(item.text == null ? "Text" : item.text,
                    new ColorRGBA(item.colour[0], item.colour[1], item.colour[2], 1f));
        }
        if ("CUTOUT".equals(item.kind) && item.file != null) {
            File file = new File(item.file);
            try {
                return workspace.props.addCutout(file, ImageImporter.load(file));
            } catch (IOException e) {
                problems.add("cutout " + file.getName());
                return null;
            }
        }
        if (item.builtIn != null) {
            BuiltInModel model = enumValue(BuiltInModel.class, item.builtIn, problems);
            return model == null ? null : workspace.props.add(model);
        }
        if (item.file != null) {
            File file = new File(item.file);
            try {
                return workspace.props.importFile(file);
            } catch (IOException e) {
                problems.add("model " + file.getName());
            }
        }
        return null;
    }

    private static void applySet(Workspace workspace, SceneData scene, List<String> problems) {
        StageSet stage = workspace.stageSet;
        stage.showNone();
        switch (scene.setKind) {
            case "SWEEP" -> stage.showSweep(new ColorRGBA(scene.setColour[0], scene.setColour[1],
                    scene.setColour[2], 1f));
            case "BUILT_IN" -> {
                BuiltInSet set = enumValue(BuiltInSet.class, scene.setName, problems);
                if (set != null) {
                    stage.showBuiltIn(set);
                }
            }
            case "FILE" -> {
                if (scene.setFile != null) {
                    File file = new File(scene.setFile);
                    try {
                        stage.importFile(file);
                    } catch (IOException e) {
                        problems.add("3D set " + file.getName());
                    }
                }
            }
            default -> {
                // "NONE": no 3D set.
            }
        }
        if (stage.getKind() != StageSet.Kind.NONE) {
            stage.setPlacement(scene.setX, scene.setZ, scene.setTurn, scene.setScale);
        }
    }

    private static <T extends Enum<T>> T enumValue(Class<T> type, String name, List<String> problems) {
        try {
            return Enum.valueOf(type, name);
        } catch (IllegalArgumentException | NullPointerException e) {
            problems.add(type.getSimpleName() + " " + name);
            return null;
        }
    }
}
