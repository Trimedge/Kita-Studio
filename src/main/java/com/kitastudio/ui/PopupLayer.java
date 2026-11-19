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

/** Lemur popups in their own view, drawn after every {@link ScrollingPage} so they stay on top. */
final class PopupLayer {

    private final Node node = new Node("Popups");
    private final Camera screen;
    // Own camera: Lemur keeps one pick ray per camera, and sharing would make the interface miss every click.
    private final Camera camera;

    /** Create after every ScrollingPage: views draw in the order they are made, and Lemur tries the last first. */
    PopupLayer(Application app) {
        screen = app.getGuiViewPort().getCamera();
        camera = screen.clone();
        node.setQueueBucket(Bucket.Gui);
        node.setCullHint(CullHint.Never);
        ViewPort view = app.getRenderManager().createPostView("Popups", camera);
        view.setClearFlags(false, false, false);
        view.attachScene(node);
        GuiGlobals.getInstance().getPopupState().setGuiNode(node);
        app.getStateManager().getState(MouseAppState.class).addCollisionRoot(node, view, PickState.PICK_LAYER_GUI);
    }

    void update(float tpf) {
        if (camera.getWidth() != screen.getWidth() || camera.getHeight() != screen.getHeight()) {
            camera.resize(screen.getWidth(), screen.getHeight(), true);
        }
        node.updateLogicalState(tpf);
    }

    void render() {
        node.updateGeometricState();
    }
}
