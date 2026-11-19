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

/** A picture behind everything in the shot, drawn in the sky layer so picture effects apply to it. */
public class Backdrop {

    private final AssetManager assetManager;
    private final Camera mainCamera;
    private final Node scene;
    private final Geometry screen;
    private final Material material;
    private final List<BackdropImage> imported = new ArrayList<>();
    private final Map<PremadeBackdrop, Texture2D> premadeTextures = new EnumMap<>(PremadeBackdrop.class);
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
        screen.setQueueBucket(Bucket.Sky);
        // The shader places it in front of the camera, so culling would wrongly hide it.
        screen.setCullHint(CullHint.Never);
        screen.setShadowMode(ShadowMode.Off);
    }

    public void show(PremadeBackdrop premade) {
        Texture2D texture = premadeTextures.computeIfAbsent(premade, key -> key.load(assetManager));
        display(texture);
        shownPremade = premade;
    }

    public BackdropImage add(File file, Image image) {
        BackdropImage added = new BackdropImage(file.getName(), file, new Texture2D(image));
        imported.add(added);
        show(added);
        return added;
    }

    public void show(BackdropImage image) {
        display(image.texture);
        shownImported = image;
    }

    public void showNone() {
        screen.removeFromParent();
        shownTexture = null;
        shownPremade = null;
        shownImported = null;
    }

    /** If the removed picture was showing, the backdrop goes back to black. */
    public void remove(BackdropImage image) {
        imported.remove(image);
        if (image == shownImported) {
            showNone();
        }
    }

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

    public PremadeBackdrop getShownPremade() {
        return shownPremade;
    }

    public BackdropImage getShownImported() {
        return shownImported;
    }

    public void clear() {
        imported.clear();
        showNone();
    }

    /** Crops the picture to cover the view without stretching; call again whenever the view changes shape. */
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
            float part = viewShape / pictureShape;
            crop.set(part, 1f, (1f - part) / 2f, 0f);
        } else {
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
