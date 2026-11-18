package com.kitastudio.ui;

import com.jme3.input.KeyInput;
import com.jme3.input.event.KeyInputEvent;
import com.jme3.input.event.MouseButtonEvent;
import com.jme3.input.event.MouseMotionEvent;
import com.simsilica.lemur.GuiGlobals;
import com.simsilica.lemur.TextField;
import com.simsilica.lemur.event.DefaultRawInputListener;

/**
 * Keyboard shortcuts for the studio (Ctrl+Z, Ctrl+E and the rest; the list is in docs/wiki/user-guide.md).
 * It also tells the workspace when the user finishes an action, so undo can record a step.
 */
final class Shortcuts extends DefaultRawInputListener {

    private final Workspace workspace;
    // The engine reports single keys, not combinations, so the modifier keys are tracked here.
    // Cmd on a Mac counts as Ctrl.
    private boolean control;
    private boolean shift;

    Shortcuts(Workspace workspace) {
        this.workspace = workspace;
    }

    @Override
    public void onKeyEvent(KeyInputEvent event) {
        int key = event.getKeyCode();
        if (key == KeyInput.KEY_LCONTROL || key == KeyInput.KEY_RCONTROL
                || key == KeyInput.KEY_LMETA || key == KeyInput.KEY_RMETA) {
            control = event.isPressed();
            return;
        }
        if (key == KeyInput.KEY_LSHIFT || key == KeyInput.KEY_RSHIFT) {
            shift = event.isPressed();
            return;
        }
        if (event.isReleased()) {
            workspace.noteActivity();
            return;
        }
        // Consumed: a popup is open (see Workspace's key guard). Typing in a box must not trigger shortcuts.
        // Mid-drag they wait too: undo could replace the dragged object, and a window opening would take the
        // mouse back from the drag (see ViewDragging).
        if (event.isConsumed() || workspace.isDraggingInView()
                || GuiGlobals.getInstance().getCurrentFocus() instanceof TextField) {
            return;
        }
        boolean handled = control ? withControl(key, event.isRepeating()) : !event.isRepeating() && plain(key);
        if (handled) {
            // Stops the same key from also moving the camera (Ctrl+S would otherwise step back).
            event.setConsumed();
        }
    }

    private boolean withControl(int key, boolean repeating) {
        // Only undo and redo repeat while held, like in other programs.
        switch (key) {
            case KeyInput.KEY_Z -> {
                if (shift) {
                    workspace.redo();
                } else {
                    workspace.undo();
                }
            }
            case KeyInput.KEY_Y -> workspace.redo();
            case KeyInput.KEY_S -> {
                if (!repeating) {
                    if (shift) {
                        workspace.saveSceneAs();
                    } else {
                        workspace.saveScene();
                    }
                }
            }
            case KeyInput.KEY_O -> {
                if (!repeating) {
                    workspace.openSceneFile();
                }
            }
            case KeyInput.KEY_N -> {
                if (!repeating) {
                    workspace.newScene();
                }
            }
            case KeyInput.KEY_E -> {
                if (!repeating) {
                    workspace.exportPhoto();
                }
            }
            default -> {
                return false;
            }
        }
        return true;
    }

    private boolean plain(int key) {
        switch (key) {
            case KeyInput.KEY_DELETE, KeyInput.KEY_BACK -> workspace.removeSelected();
            case KeyInput.KEY_ESCAPE -> workspace.select(null);
            case KeyInput.KEY_G -> workspace.toggleThirds();
            case KeyInput.KEY_H -> workspace.toggleLightShapes();
            case KeyInput.KEY_T -> workspace.toggleTripod();
            case KeyInput.KEY_F1 -> workspace.showShortcuts();
            default -> {
                int view = viewNumber(key);
                if (view < 0) {
                    return false;
                }
                workspace.goToView(view);
            }
        }
        return true;
    }

    // Keys 1 to 9 jump to saved views 1 to 9; -1 for any other key.
    private static int viewNumber(int key) {
        return key >= KeyInput.KEY_1 && key <= KeyInput.KEY_9 ? key - KeyInput.KEY_1 : -1;
    }

    @Override
    public void onMouseButtonEvent(MouseButtonEvent event) {
        if (event.isReleased()) {
            workspace.noteActivity();
        }
    }

    @Override
    public void onMouseMotionEvent(MouseMotionEvent event) {
        // Scrolling over a slider changes it without a click.
        if (event.getDeltaWheel() != 0) {
            workspace.noteActivity();
        }
    }
}
