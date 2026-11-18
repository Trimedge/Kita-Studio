package com.kitastudio.ui;

import com.jme3.app.Application;
import com.jme3.renderer.Camera;
import com.jme3.renderer.ViewPort;
import com.jme3.renderer.queue.RenderQueue.Bucket;
import com.jme3.scene.Node;
import com.jme3.scene.Spatial.CullHint;
import com.simsilica.lemur.GuiGlobals;
import com.simsilica.lemur.event.MouseAppState;
import com.simsilica.lemur.event.PickState;

/**
 * Menus and windows (Lemur popups) in a view of their own, drawn after every {@link ScrollingPage}, so they stay
 * on top of scrolled dock pages and the dimming of a window covers them too.
 */
final class PopupLayer {

    private final Node node = new Node("Popups");
    // The interface's camera follows the window; this one copies its size.
    private final Camera screen;
    // Its own camera, not the interface's: Lemur keeps one pick ray per camera, built from the depth of the
    // first root it checks. Sharing would hand the interface a ray made for this (usually empty) layer, which
    // starts below the docks and misses every click.
    private final Camera camera;

    /** Create after every ScrollingPage: views draw in the order they are made, and Lemur tries the last first. */
    PopupLayer(Application app) {
        screen = app.getGuiViewPort().getCamera();
        camera = screen.clone();
        // Laid out like the interface itself: screen pixels, drawn in order of depth.
        node.setQueueBucket(Bucket.Gui);
        node.setCullHint(CullHint.Never);
        ViewPort view = app.getRenderManager().createPostView("Popups", camera);
        view.setClearFlags(false, false, false);
        view.attachScene(node);
        GuiGlobals.getInstance().getPopupState().setGuiNode(node);
        app.getStateManager().getState(MouseAppState.class).addCollisionRoot(node, view, PickState.PICK_LAYER_GUI);
    }

    /** Call every frame, before {@link #render}. */
    void update(float tpf) {
        if (camera.getWidth() != screen.getWidth() || camera.getHeight() != screen.getHeight()) {
            camera.resize(screen.getWidth(), screen.getHeight(), true);
        }
        node.updateLogicalState(tpf);
    }

    /** Call after every update, just before drawing. */
    void render() {
        node.updateGeometricState();
    }
}
