package com.kitastudio.scene;

import com.jme3.asset.AssetManager;
import com.jme3.material.Material;
import com.jme3.math.Vector4f;
import com.jme3.renderer.Camera;
import com.jme3.renderer.queue.RenderQueue.Bucket;
import com.jme3.renderer.queue.RenderQueue.ShadowMode;
import com.jme3.scene.Geometry;
import com.jme3.scene.Node;
import com.jme3.scene.Spatial.CullHint;
import com.jme3.scene.shape.Quad;
import com.jme3.texture.Image;
import com.jme3.texture.Texture2D;
import java.io.File;
import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/**
 * A picture behind everything in the shot, like a printed backdrop in a studio: one of the premade ones,
 * one the user imported, or none (plain studio black).
 *
 * It is drawn as part of the 3D scene, in the "sky" layer that always sits behind every object, so the
 * picture effects apply to it too. The picture is cropped to cover the view without stretching.
 */
public class Backdrop {

    private final AssetManager assetManager;
    private final Camera mainCamera;
    private final Node scene;
    private final Geometry screen;
    private final Material material;
    private final List<BackdropImage> imported = new ArrayList<>();
    // Premade pictures are loaded the first time they are shown, then kept.
    private final Map<PremadeBackdrop, Texture2D> premadeTextures = new EnumMap<>(PremadeBackdrop.class);
    // Reused when the view changes size.
    private final Vector4f crop = new Vector4f(1, 1, 0, 0);

    private Texture2D shownTexture;
    private PremadeBackdrop shownPremade;
    private BackdropImage shownImported;

    public Backdrop(AssetManager assetManager, Node scene, Camera mainCamera) {
        this.assetManager = assetManager;
        this.scene = scene;
        this.mainCamera = mainCamera;

        material = new Material(assetManager, "MatDefs/Backdrop.j3md");
        screen = new Geometry("Backdrop", new Quad(2, 2));
        screen.setMaterial(material);
        // The sky layer is drawn behind everything else.
        screen.setQueueBucket(Bucket.Sky);
        // The shader puts it in front of the camera wherever the camera looks, so never skip drawing it.
        screen.setCullHint(CullHint.Never);
        screen.setShadowMode(ShadowMode.Off);
    }

    /** Shows one of the premade backdrops. */
    public void show(PremadeBackdrop premade) {
        Texture2D texture = premadeTextures.computeIfAbsent(premade, key -> key.load(assetManager));
        display(texture);
        shownPremade = premade;
    }

    /** Adds a picture read from {@code file} to the library and shows it. */
    public BackdropImage add(File file, Image image) {
        BackdropImage added = new BackdropImage(file.getName(), file, new Texture2D(image));
        imported.add(added);
        show(added);
        return added;
    }

    /** Shows a picture the user imported earlier. */
    public void show(BackdropImage image) {
        display(image.texture);
        shownImported = image;
    }

    /** Shows no picture: plain studio black. */
    public void showNone() {
        screen.removeFromParent();
        shownTexture = null;
        shownPremade = null;
        shownImported = null;
    }

    /** Takes an imported picture out of the library; if it was showing, the backdrop goes back to black. */
    public void remove(BackdropImage image) {
        imported.remove(image);
        if (image == shownImported) {
            showNone();
        }
    }

    /** The pictures the user imported, in the order they were added. */
    public List<BackdropImage> getImported() {
        return Collections.unmodifiableList(imported);
    }

    public boolean isShowing(PremadeBackdrop premade) {
        return premade == shownPremade;
    }

    public boolean isShowing(BackdropImage image) {
        return image == shownImported;
    }

    public boolean isEmpty() {
        return shownTexture == null;
    }

    /** The premade backdrop showing now, or null. */
    public PremadeBackdrop getShownPremade() {
        return shownPremade;
    }

    /** The imported picture showing now, or null. */
    public BackdropImage getShownImported() {
        return shownImported;
    }

    /** Forgets every imported picture and shows none, for example before opening a saved scene. */
    public void clear() {
        imported.clear();
        showNone();
    }

    /**
     * Crops the picture so it covers the 3D view without stretching, like "cover" on a phone wallpaper.
     * Call again whenever the view changes shape (docks opened or closed, window resized).
     */
    public void fitView() {
        if (shownTexture == null) {
            return;
        }
        float viewWidth = (mainCamera.getViewPortRight() - mainCamera.getViewPortLeft()) * mainCamera.getWidth();
        float viewHeight = (mainCamera.getViewPortTop() - mainCamera.getViewPortBottom()) * mainCamera.getHeight();
        if (viewWidth <= 0 || viewHeight <= 0) {
            return;
        }
        Image image = shownTexture.getImage();
        float viewShape = viewWidth / viewHeight;
        float pictureShape = (float) image.getWidth() / image.getHeight();
        if (pictureShape > viewShape) {
            // The picture is wider than the view: show its middle part, full height.
            float part = viewShape / pictureShape;
            crop.set(part, 1f, (1f - part) / 2f, 0f);
        } else {
            // The picture is taller than the view: show its middle part, full width.
            float part = pictureShape / viewShape;
            crop.set(1f, part, 0f, (1f - part) / 2f);
        }
        material.setVector4("Crop", crop);
    }

    private void display(Texture2D texture) {
        shownTexture = texture;
        shownPremade = null;
        shownImported = null;
        material.setTexture("ColorMap", texture);
        if (screen.getParent() == null) {
            scene.attachChild(screen);
        }
        fitView();
    }
}
