package com.kitastudio.ui;

import com.jme3.input.InputManager;
import com.jme3.input.KeyInput;
import com.jme3.input.MouseInput;
import com.jme3.input.event.KeyInputEvent;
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
 * Mouse work in the 3D view: left-drag moves an object or light (Shift + drag lifts an object), right-drag looks
 * around, or circles the selected object when orbiting is on, where the wheel also moves closer or farther.
 * Consumes what it handles, so the camera and the interface leave it alone.
 */
final class ViewDragging extends DefaultRawInputListener {

    // How far a light moves for each pixel the mouse moves: degrees around the subject, metres up or down.
    private static final float DEGREES_PER_PIXEL = 0.35f;
    private static final float METRES_PER_PIXEL = 0.012f;
    // How far the camera turns for each pixel the mouse moves, in radians; the engine's fly camera speed.
    private static final float LOOK_PER_PIXEL = 1f / 1024f;
    // How far the camera circles an object for each pixel, in radians (about a third of a degree).
    private static final float ORBIT_PER_PIXEL = 0.006f;
    // The engine counts 120 for each click of the mouse wheel.
    private static final float WHEEL_UNITS_PER_CLICK = 120f;

    private final Workspace workspace;
    // Reused on every mouse move while dragging (AGENTS.md rule 3: no new objects per frame).
    private final Ray ray = new Ray();
    private final Vector3f point = new Vector3f();
    // Orbiting: the middle of the object the camera circles. Lifting: the level direction the lift plane faces.
    private final Vector3f orbitTarget = new Vector3f();
    private final Vector3f liftFacing = new Vector3f();
    // Axis drags: the object's or light's place and the gizmo's middle when the drag started.
    private final Vector3f axisOrigin = new Vector3f();
    private final Vector3f startPlace = new Vector3f();
    private final Vector3f scratch = new Vector3f();

    // What is being dragged: an object or a light, or neither.
    private Prop draggedProp;
    private StudioLight draggedLight;
    // True while the right button is held to look around.
    private boolean looking;
    // While looking: whether the camera circles the selected object instead of turning on the spot.
    private boolean orbiting;
    // Whether Shift is held, and whether the dragged object is being lifted rather than slid.
    private boolean shift;
    private boolean lifting;
    // The gizmo axis an object or light is being dragged along (MoveGizmo.X, Y or Z), or -1 for a free drag.
    private int dragAxis = -1;
    // Where along that axis the pointer was when the drag started, in metres from axisOrigin.
    private float axisStart;
    // Whether the interface took mouse clicks before a drag paused it, to put back afterwards.
    private boolean interfaceWasOn;
    // For objects: offset from the point under the mouse, so the object does not jump when a drag starts or
    // switches between sliding and lifting.
    private float offsetX;
    private float offsetY;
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
        dragAxis = -1;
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
            orbiting = workspace.orbitTarget(orbitTarget);
            workspace.getApplication().getInputManager().setCursorVisible(false);
        }
    }

    @Override
    public void onKeyEvent(KeyInputEvent event) {
        if (event.getKeyCode() == KeyInput.KEY_LSHIFT || event.getKeyCode() == KeyInput.KEY_RSHIFT) {
            shift = event.isPressed();
        }
    }

    // Picks whatever is nearest under the pointer: an object or a light marker.
    private void startDrag(MouseButtonEvent event) {
        workspace.camera.rayThrough(event.getX(), event.getY(), ray);
        // An arrow of the move gizmo comes first: it sits on top of the selected object or light.
        int axis = workspace.gizmo().axisAt(event.getX(), event.getY());
        Object selected = workspace.selected();
        if (axis >= 0 && (selected instanceof Prop || selected instanceof StudioLight)
                && startAxisDrag(selected, axis)) {
            event.setConsumed();
            pauseInterface();
            if (selected instanceof Prop selectedProp) {
                draggedProp = selectedProp;
            } else {
                draggedLight = (StudioLight) selected;
            }
            return;
        }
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
        anchor(prop, shift);
        workspace.select(prop);
    }

    // Starts sliding (on the level the object stands at) or lifting (on an upright plane facing the camera) from
    // where the pointer is now, so the object does not jump.
    private void anchor(Prop prop, boolean lift) {
        lifting = lift;
        liftFacing.set(ray.getDirection().x, 0f, ray.getDirection().z);
        if (lifting) {
            offsetY = heightUnderPointer(prop) == null ? 0f : prop.getY() - point.y;
        } else if (workspace.props.pointAtHeight(ray, prop.getY(), point)) {
            offsetX = prop.getX() - point.x;
            offsetZ = prop.getZ() - point.z;
        } else {
            offsetX = 0;
            offsetZ = 0;
        }
    }

    // Where the pointer's ray meets the upright plane through the object that faces the camera, in {@code point};
    // null when the ray runs along the plane.
    private Vector3f heightUnderPointer(Prop prop) {
        float along = ray.getDirection().dot(liftFacing);
        if (FastMath.abs(along) < 0.0001f) {
            return null;
        }
        point.set(prop.getX(), 0f, prop.getZ()).subtractLocal(ray.getOrigin());
        float distance = point.dot(liftFacing) / along;
        return point.set(ray.getDirection()).multLocal(distance).addLocal(ray.getOrigin());
    }

    @Override
    public void onMouseMotionEvent(MouseMotionEvent event) {
        if (event.getDeltaWheel() != 0 && !isActive()) {
            dollyTowardsSelection(event);
            return;
        }
        if (!isActive()) {
            // Shows which arrow a click would grab; over a dock the arrows are hidden behind it.
            boolean overView = workspace.isOverView(event.getX(), event.getY());
            workspace.gizmo().highlight(overView ? workspace.gizmo().axisAt(event.getX(), event.getY()) : -1);
            return;
        }
        if (looking) {
            // Uses how far the mouse moved; the hidden pointer's position can run off the window.
            event.setConsumed();
            if (orbiting) {
                // Like grabbing the world: drag right and the object turns right, drag down and the camera rises.
                workspace.camera.orbit(orbitTarget, -event.getDX() * ORBIT_PER_PIXEL,
                        -event.getDY() * ORBIT_PER_PIXEL);
            } else {
                workspace.camera.turn(-event.getDX() * LOOK_PER_PIXEL, event.getDY() * LOOK_PER_PIXEL);
            }
            return;
        }
        if (draggedLight != null && dragAxis < 0) {
            event.setConsumed();
            moveLight(event.getX() - lastX, event.getY() - lastY);
            lastX = event.getX();
            lastY = event.getY();
            return;
        }
        if (draggedProp == null && draggedLight == null) {
            return;
        }
        event.setConsumed();
        workspace.camera.rayThrough(event.getX(), event.getY(), ray);
        if (dragAxis >= 0) {
            moveAlongAxis();
            return;
        }
        Prop prop = draggedProp;
        if (shift != lifting) {
            anchor(prop, shift);
        }
        if (lifting) {
            if (heightUnderPointer(prop) != null) {
                workspace.props.setPlacement(prop, prop.getX(), point.y + offsetY, prop.getZ(), prop.getTurn(),
                        prop.getSize());
            }
        } else if (workspace.props.pointAtHeight(ray, prop.getY(), point)) {
            // Beyond the horizon the pointer misses the object's level; the object waits where it is.
            workspace.props.setPlacement(prop, point.x + offsetX, prop.getY(), point.z + offsetZ, prop.getTurn(),
                    prop.getSize());
        }
    }

    // The wheel over the 3D view, with orbiting on and an object selected, moves the camera closer or farther.
    private void dollyTowardsSelection(MouseMotionEvent event) {
        if (!workspace.isOverView(event.getX(), event.getY())
                || GuiGlobals.getInstance().getPopupState().hasActivePopups()
                || !workspace.orbitTarget(orbitTarget)) {
            return;
        }
        event.setConsumed();
        workspace.camera.dolly(orbitTarget, event.getDeltaWheel() / WHEEL_UNITS_PER_CLICK);
        workspace.noteActivity();
    }

    // Starts dragging an object or light along one axis from where the pointer meets that axis; false when the
    // axis points along the pointer's line of sight, where the drag could not follow the pointer.
    private boolean startAxisDrag(Object item, int axis) {
        if (item instanceof Prop prop) {
            workspace.props.centreOf(prop, axisOrigin);
            startPlace.set(prop.getX(), prop.getY(), prop.getZ());
        } else {
            workspace.lights.positionOf((StudioLight) item, axisOrigin);
            startPlace.set(axisOrigin);
        }
        float along = MoveGizmo.along(axis, axisOrigin, ray, scratch);
        if (Float.isNaN(along)) {
            return false;
        }
        dragAxis = axis;
        axisStart = along;
        return true;
    }

    // Moves the object or light along the drag axis by as far as the pointer has moved along it since the drag
    // started. A light keeps facing the subject, and its distance limits apply, so it may stop or swing round.
    private void moveAlongAxis() {
        float along = MoveGizmo.along(dragAxis, axisOrigin, ray, scratch);
        if (Float.isNaN(along)) {
            return;
        }
        scratch.set(MoveGizmo.direction(dragAxis)).multLocal(along - axisStart).addLocal(startPlace);
        if (draggedProp != null) {
            Prop prop = draggedProp;
            workspace.props.setPlacement(prop, scratch.x, scratch.y, scratch.z, prop.getTurn(), prop.getSize());
        } else {
            workspace.lights.placeAt(draggedLight, scratch);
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
