package com.kitastudio.ui;

import com.jme3.input.MouseInput;
import com.jme3.input.event.MouseButtonEvent;
import com.jme3.input.event.MouseMotionEvent;
import com.jme3.math.FastMath;
import com.jme3.math.Ray;
import com.jme3.math.Vector3f;
import com.kitastudio.lights.StudioLight;
import com.kitastudio.scene.Prop;
import com.simsilica.lemur.event.DefaultRawInputListener;

/**
 * Click an object or a light in the 3D view to select it; hold the button and drag to move it.
 * Objects slide across the floor under the pointer. Lights move the way a photographer moves a stand:
 * drag sideways to walk the light around the subject, drag up or down to raise or lower it. (Lights hang
 * above eye level, where the floor is not under the pointer, so they follow the mouse's movement instead.)
 * Looking around is on the right mouse button (see {@link CameraKeys}), so the two never clash.
 *
 * This listens to the mouse before the camera does. The engine hands every mouse event first to
 * "raw" listeners like this one, in the order they were added, and only then to the camera's
 * controls; an event marked as consumed goes no further. The interface (Lemur) adds its listener
 * first, so a click on a panel is consumed there and never reaches this; a click on an object or
 * light is consumed here, so the camera does not turn while it moves.
 */
final class ViewDragging extends DefaultRawInputListener {

    // How far a light moves for each pixel the mouse moves: degrees around the subject, metres up or down.
    private static final float DEGREES_PER_PIXEL = 0.35f;
    private static final float METRES_PER_PIXEL = 0.012f;

    private final Workspace workspace;
    // Reused on every mouse move while dragging (AGENTS.md rule 3: no new objects per frame).
    private final Ray ray = new Ray();
    private final Vector3f point = new Vector3f();

    // What is being dragged: an object or a light, or neither.
    private Prop draggedProp;
    private StudioLight draggedLight;
    // For objects: how far the object's centre is from the floor point under the mouse, so it does not jump
    // to put its centre under the pointer when the drag starts.
    private float offsetX;
    private float offsetZ;
    // For lights: where the mouse was last time, to measure how far it moved.
    private int lastX;
    private int lastY;

    ViewDragging(Workspace workspace) {
        this.workspace = workspace;
    }

    @Override
    public void onMouseButtonEvent(MouseButtonEvent event) {
        if (event.getButtonIndex() != MouseInput.BUTTON_LEFT) {
            return;
        }
        if (event.isPressed()) {
            startDrag(event);
        } else if (draggedProp != null || draggedLight != null) {
            event.setConsumed();
            Object finished = draggedProp != null ? draggedProp : draggedLight;
            draggedProp = null;
            draggedLight = null;
            // The sliders show the old position while dragging; show the new one now.
            workspace.select(finished);
        }
    }

    // Picks whatever is nearest under the pointer: an object or a light marker.
    private void startDrag(MouseButtonEvent event) {
        workspace.camera.rayThrough(event.getX(), event.getY(), ray);
        Prop prop = workspace.props.pick(ray);
        StudioLight light = workspace.lights.pick(ray);
        if (light != null && (prop == null || workspace.lights.getPickDistance() < workspace.props.getPickDistance())) {
            event.setConsumed();
            draggedLight = light;
            lastX = event.getX();
            lastY = event.getY();
            workspace.select(light);
            return;
        }
        if (prop == null) {
            // Empty space or the floor: nothing to pick.
            return;
        }
        event.setConsumed();
        draggedProp = prop;
        if (workspace.props.pointOnFloor(ray, point)) {
            offsetX = prop.getX() - point.x;
            offsetZ = prop.getZ() - point.z;
        } else {
            offsetX = 0;
            offsetZ = 0;
        }
        workspace.select(prop);
    }

    @Override
    public void onMouseMotionEvent(MouseMotionEvent event) {
        if (draggedLight != null) {
            event.setConsumed();
            moveLight(event.getX() - lastX, event.getY() - lastY);
            lastX = event.getX();
            lastY = event.getY();
            return;
        }
        if (draggedProp == null) {
            return;
        }
        event.setConsumed();
        workspace.camera.rayThrough(event.getX(), event.getY(), ray);
        // Above the horizon the pointer is not over the floor; the object waits where it is.
        if (workspace.props.pointOnFloor(ray, point)) {
            workspace.props.setPlacement(draggedProp, point.x + offsetX, point.z + offsetZ,
                    draggedProp.getTurn(), draggedProp.getSize());
        }
    }

    // Sideways walks the light around the subject, up and down raises and lowers it (screen y counts upwards).
    // A light behind the subject moves the other way round the circle for the same mouse movement, so the
    // turn is flipped there: either way the light goes the way the mouse does.
    private void moveLight(int dx, int dy) {
        StudioLight light = draggedLight;
        float side = FastMath.cos(light.getAngle() * FastMath.DEG_TO_RAD) >= 0 ? 1f : -1f;
        workspace.lights.setPlacement(light, light.getAngle() + side * dx * DEGREES_PER_PIXEL,
                light.getHeight() + dy * METRES_PER_PIXEL, light.getDistance());
    }
}
