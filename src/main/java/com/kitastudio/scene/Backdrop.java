package com.kitastudio.scene;

import com.jme3.asset.AssetManager;
import com.jme3.renderer.Camera;
import com.jme3.renderer.RenderManager;
import com.jme3.renderer.ViewPort;
import com.jme3.renderer.queue.RenderQueue.Bucket;
import com.jme3.scene.Node;
import com.jme3.texture.Image;
import com.jme3.texture.Texture2D;
import com.jme3.ui.Picture;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * A flat picture drawn behind the whole 3D scene, like a printed backdrop in a studio.
 * It is drawn in its own view before the main one, so the props always appear in front of it.
 *
 * Every imported picture is kept in a small library, so the user can switch between them;
 * one (or none) is shown at a time.
 */
public class Backdrop {

    private final AssetManager assetManager;
    private final Camera mainCamera;
    private final Node node = new Node("Backdrop");
    private final Picture picture = new Picture("BackdropPicture");
    private final List<BackdropImage> library = new ArrayList<>();
    private BackdropImage current;

    public Backdrop(AssetManager assetManager, RenderManager renderManager, ViewPort mainView) {
        this.assetManager = assetManager;
        this.mainCamera = mainView.getCamera();

        // The Gui bucket draws flat, in pixels, ignoring the 3D camera.
        node.setQueueBucket(Bucket.Gui);
        ViewPort backgroundView = renderManager.createPreView("Backdrop", mainCamera.clone());
        backgroundView.setClearFlags(true, true, true);
        backgroundView.attachScene(node);

        // The main view must not wipe the colour the backdrop just drew; it still clears depth.
        mainView.setClearFlags(false, true, true);
        refresh();
    }

    /** Adds a picture to the library and shows it. */
    public BackdropImage add(String name, Image image) {
        BackdropImage added = new BackdropImage(name, new Texture2D(image));
        library.add(added);
        show(added);
        return added;
    }

    /** Shows a picture from the library behind the scene, or nothing (plain studio black) when null. */
    public void show(BackdropImage image) {
        current = image;
        if (image == null) {
            picture.removeFromParent();
        } else {
            picture.setTexture(assetManager, image.texture, false);
            node.attachChild(picture);
            fitView();
        }
        refresh();
    }

    /** Takes a picture out of the library; if it was showing, the backdrop goes back to plain black. */
    public void remove(BackdropImage image) {
        library.remove(image);
        if (image == current) {
            show(null);
        }
    }

    /** The imported pictures, in the order they were added. */
    public List<BackdropImage> getAll() {
        return Collections.unmodifiableList(library);
    }

    /** The picture showing now, or null for none. */
    public BackdropImage getCurrent() {
        return current;
    }

    /**
     * Scales the picture so it covers the part of the window the 3D view uses, cropping the edges
     * that stick out, like "cover" on a phone wallpaper. Call again whenever the 3D view changes size,
     * for example when the sidebar opens or closes.
     */
    public void fitView() {
        if (current == null) {
            return;
        }
        Image image = current.texture.getImage();
        float viewLeft = mainCamera.getViewPortLeft() * mainCamera.getWidth();
        float viewWidth = (mainCamera.getViewPortRight() - mainCamera.getViewPortLeft()) * mainCamera.getWidth();
        float viewHeight = mainCamera.getHeight();
        float scale = Math.max(viewWidth / image.getWidth(), viewHeight / image.getHeight());
        float width = image.getWidth() * scale;
        float height = image.getHeight() * scale;
        picture.setWidth(width);
        picture.setHeight(height);
        // Anything sticking out to the left ends up under the sidebar.
        picture.setPosition(viewLeft + (viewWidth - width) / 2f, (viewHeight - height) / 2f);
        refresh();
    }

    // Extra views are not updated by the application, so the node must be refreshed after each change.
    private void refresh() {
        node.updateLogicalState(0f);
        node.updateGeometricState();
    }
}
