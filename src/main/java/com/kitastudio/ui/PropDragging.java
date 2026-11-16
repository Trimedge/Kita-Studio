package com.kitastudio.ui;

import com.jme3.input.MouseInput;
import com.jme3.input.RawInputListener;
import com.jme3.input.event.JoyAxisEvent;
import com.jme3.input.event.JoyButtonEvent;
import com.jme3.input.event.KeyInputEvent;
import com.jme3.input.event.MouseButtonEvent;
import com.jme3.input.event.MouseMotionEvent;
import com.jme3.input.event.TouchEvent;
import com.jme3.math.Ray;
import com.jme3.math.Vector3f;
import com.kitastudio.scene.Prop;

/**
 * Click an object in the 3D view to select it; hold the button and drag to slide it across the floor.
 * Looking around is on the right mouse button (see {@link CameraKeys}), so the two never clash.
 *
 * This listens to the mouse before the camera does. The engine hands every mouse event first to
 * "raw" listeners like this one, in the order they were added, and only then to the camera's
 * controls; an event marked as consumed goes no further. The interface (Lemur) adds its listener
 * first, so a click on a panel is consumed there and never reaches this; a click on an object is
 * consumed here, so the camera does not turn while the object moves.
 */
final class PropDragging implements RawInputListener {

    private final Workspace workspace;
    // Reused on every mouse move while dragging (AGENTS.md rule 3: no new objects per frame).
    private final Ray ray = new Ray();
    private final Vector3f floorPoint = new Vector3f();

    // The object being dragged, or null.
    private Prop dragged;
    // How far the object's centre is from the floor point under the mouse, so it does not jump
    // to put its centre under the pointer when the drag starts.
    private float offsetX;
    private float offsetZ;

    PropDragging(Workspace workspace) {
        this.workspace = workspace;
    }

    @Override
    public void onMouseButtonEvent(MouseButtonEvent event) {
        if (event.getButtonIndex() != MouseInput.BUTTON_LEFT) {
            return;
        }
        if (event.isPressed()) {
            startDrag(event);
        } else if (dragged != null) {
            event.setConsumed();
            Prop finished = dragged;
            dragged = null;
            // The sliders show the old position while dragging; show the new one now.
            workspace.select(finished);
        }
    }

    private void startDrag(MouseButtonEvent event) {
        workspace.camera.rayThrough(event.getX(), event.getY(), ray);
        Prop prop = workspace.props.pick(ray);
        if (prop == null) {
            // Empty space or the floor: nothing to pick.
            return;
        }
        event.setConsumed();
        dragged = prop;
        if (workspace.props.pointOnFloor(ray, floorPoint)) {
            offsetX = prop.getX() - floorPoint.x;
            offsetZ = prop.getZ() - floorPoint.z;
        } else {
            offsetX = 0;
            offsetZ = 0;
        }
        workspace.select(prop);
    }

    @Override
    public void onMouseMotionEvent(MouseMotionEvent event) {
        if (dragged == null) {
            return;
        }
        event.setConsumed();
        workspace.camera.rayThrough(event.getX(), event.getY(), ray);
        // Above the horizon the pointer is not over the floor; the object waits where it is.
        if (workspace.props.pointOnFloor(ray, floorPoint)) {
            workspace.props.setPlacement(dragged, floorPoint.x + offsetX, floorPoint.z + offsetZ,
                    dragged.getTurn(), dragged.getSize());
        }
    }

    // The other kinds of input are not used here.

    @Override
    public void beginInput() {
    }

    @Override
    public void endInput() {
    }

    @Override
    public void onJoyAxisEvent(JoyAxisEvent event) {
    }

    @Override
    public void onJoyButtonEvent(JoyButtonEvent event) {
    }

    @Override
    public void onKeyEvent(KeyInputEvent event) {
    }

    @Override
    public void onTouchEvent(TouchEvent event) {
    }
}
