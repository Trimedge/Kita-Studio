package com.kitastudio.ui;

import com.jme3.input.InputManager;
import com.jme3.input.MouseInput;
import com.jme3.input.event.MouseButtonEvent;
import com.jme3.input.event.MouseMotionEvent;
import com.jme3.math.FastMath;
import com.jme3.math.Ray;
import com.jme3.math.Vector3f;
import com.kitastudio.lights.StudioLight;
import com.kitastudio.scene.Prop;
import com.simsilica.lemur.GuiGlobals;
import com.simsilica.lemur.event.DefaultRawInputListener;

/**
 * Mouse work in the 3D view: left-drag moves an object or light, right-drag looks around. Consumes what it
 * handles, so the camera and the interface leave it alone.
 */
final class ViewDragging extends DefaultRawInputListener {

    // How far a light moves for each pixel the mouse moves: degrees around the subject, metres up or down.
    private static final float DEGREES_PER_PIXEL = 0.35f;
    private static final float METRES_PER_PIXEL = 0.012f;
    // How far the camera turns for each pixel the mouse moves, in radians; the engine's fly camera speed.
    private static final float LOOK_PER_PIXEL = 1f / 1024f;

    private final Workspace workspace;
    // Reused on every mouse move while dragging (AGENTS.md rule 3: no new objects per frame).
    private final Ray ray = new Ray();
    private final Vector3f point = new Vector3f();

    // What is being dragged: an object or a light, or neither.
    private Prop draggedProp;
    private StudioLight draggedLight;
    // True while the right button is held to look around.
    private boolean looking;
    // Whether the interface took mouse clicks before a drag paused it, to put back afterwards.
    private boolean interfaceWasOn;
    // For objects: offset from the floor point under the mouse, so the object does not jump when the drag starts.
    private float offsetX;
    private float offsetZ;
    // For lights: where the mouse was last time, to measure how far it moved.
    private int lastX;
    private int lastY;

    ViewDragging(Workspace workspace) {
        this.workspace = workspace;
    }

    /** True while the mouse is moving something in the view or looking around. */
    boolean isActive() {
        return draggedProp != null || draggedLight != null || looking;
    }

    // This listener runs after the interface's, so it only sees presses that missed every panel: presses in the
    // 3D view. The interface would also swallow the release if the pointer is over a panel by then, and a hidden
    // pointer drifts while looking around; so the interface ignores the mouse until the button comes back up.
    // Lemur hides the pointer when its mouse handling is switched off, so its visibility is put back each time.
    private void pauseInterface() {
        if (!isActive()) {
            InputManager input = workspace.getApplication().getInputManager();
            boolean pointerShown = input.isCursorVisible();
            interfaceWasOn = GuiGlobals.getInstance().isCursorEventsEnabled();
            GuiGlobals.getInstance().setCursorEventsEnabled(false, true);
            input.setCursorVisible(pointerShown);
        }
    }

    private void resumeInterface() {
        if (!isActive()) {
            GuiGlobals.getInstance().setCursorEventsEnabled(interfaceWasOn, true);
            workspace.getApplication().getInputManager().setCursorVisible(true);
        }
    }

    @Override
    public void onMouseButtonEvent(MouseButtonEvent event) {
        if (event.getButtonIndex() == MouseInput.BUTTON_RIGHT) {
            lookButton(event);
            return;
        }
        if (event.getButtonIndex() != MouseInput.BUTTON_LEFT) {
            return;
        }
        // The release; or a press while still dragging, which means the release was lost: just end the drag then.
        if (draggedProp != null || draggedLight != null) {
            finishDrag(event);
        } else if (event.isPressed() && !looking) {
            startDrag(event);
        }
    }

    private void finishDrag(MouseButtonEvent event) {
        event.setConsumed();
        Object finished = draggedProp != null ? draggedProp : draggedLight;
        draggedProp = null;
        draggedLight = null;
        resumeInterface();
        // The sliders show the old position while dragging; show the new one now.
        workspace.select(finished);
    }

    // Right button: look around while it is held, with the pointer hidden. Nothing happens on a locked tripod.
    private void lookButton(MouseButtonEvent event) {
        // The release; or a press while still looking, which means the release was lost.
        if (looking) {
            event.setConsumed();
            looking = false;
            resumeInterface();
        } else if (event.isPressed() && draggedProp == null && draggedLight == null
                && !workspace.camera.isLocked()) {
            event.setConsumed();
            pauseInterface();
            looking = true;
            workspace.getApplication().getInputManager().setCursorVisible(false);
        }
    }

    // Picks whatever is nearest under the pointer: an object or a light marker.
    private void startDrag(MouseButtonEvent event) {
        workspace.camera.rayThrough(event.getX(), event.getY(), ray);
        Prop prop = workspace.props.pick(ray);
        StudioLight light = workspace.lights.pick(ray);
        if (light != null && (prop == null || workspace.lights.getPickDistance() < workspace.props.getPickDistance())) {
            event.setConsumed();
            pauseInterface();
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
        pauseInterface();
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
        if (looking) {
            // Uses how far the mouse moved; the hidden pointer's position can run off the window.
            event.setConsumed();
            workspace.camera.turn(-event.getDX() * LOOK_PER_PIXEL, event.getDY() * LOOK_PER_PIXEL);
            return;
        }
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

    // Screen y counts up. Behind the subject the turn is flipped, so the light always goes the way the mouse does.
    private void moveLight(int dx, int dy) {
        StudioLight light = draggedLight;
        float side = FastMath.cos(light.getAngle() * FastMath.DEG_TO_RAD) >= 0 ? 1f : -1f;
        workspace.lights.setPlacement(light, light.getAngle() + side * dx * DEGREES_PER_PIXEL,
                light.getHeight() + dy * METRES_PER_PIXEL, light.getDistance());
    }
}
