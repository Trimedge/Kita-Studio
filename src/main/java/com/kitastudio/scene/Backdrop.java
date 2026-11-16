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

/**
 * A flat picture drawn behind the whole 3D scene, like a printed backdrop in a studio.
 * It is drawn in its own view before the main one, so the model always appears in front of it.
 */
public class Backdrop {

    private final AssetManager assetManager;
    private final Camera mainCamera;
    private final Node node = new Node("Backdrop");
    private final Picture picture = new Picture("BackdropPicture");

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

    /** Shows the image behind the scene, filling the 3D view without stretching it. */
    public void show(Image image) {
        picture.setTexture(assetManager, new Texture2D(image), false);
        coverView(image.getWidth(), image.getHeight());
        if (picture.getParent() == null) {
            node.attachChild(picture);
        }
        refresh();
    }

    // Scales the picture so it covers the part of the window the 3D view uses, cropping the edges
    // that stick out, like "cover" on a phone wallpaper. Anything sticking out to the left ends up
    // under the sidebar.
    private void coverView(int imageWidth, int imageHeight) {
        float viewLeft = mainCamera.getViewPortLeft() * mainCamera.getWidth();
        float viewWidth = (mainCamera.getViewPortRight() - mainCamera.getViewPortLeft()) * mainCamera.getWidth();
        float viewHeight = mainCamera.getHeight();
        float scale = Math.max(viewWidth / imageWidth, viewHeight / imageHeight);
        float width = imageWidth * scale;
        float height = imageHeight * scale;
        picture.setWidth(width);
        picture.setHeight(height);
        picture.setPosition(viewLeft + (viewWidth - width) / 2f, (viewHeight - height) / 2f);
    }

    // Extra views are not updated by the application, so the node must be refreshed after each change.
    private void refresh() {
        node.updateLogicalState(0f);
        node.updateGeometricState();
    }
}
