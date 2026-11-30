package com.kitastudio.ui;

import com.jme3.input.KeyInput;
import com.jme3.input.event.KeyInputEvent;
import com.jme3.input.event.MouseButtonEvent;
import com.simsilica.lemur.GuiGlobals;
import com.simsilica.lemur.TextField;
import com.simsilica.lemur.event.DefaultRawInputListener;

/** Keyboard shortcuts; also tells the workspace when an action finishes, so undo can record a step. */
final class Shortcuts extends DefaultRawInputListener {

    private final Workspace workspace;
    // The engine reports single keys, so modifiers are tracked here; Cmd counts as Ctrl.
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
        // Consumed: a popup is open (see Workspace's key guard). Mid-drag too: undo could replace the dragged object.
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
                    if (shift) {
                        workspace.exportSavedViews();
                    } else {
                        workspace.exportPhoto();
                    }
                }
            }
            case KeyInput.KEY_P -> {
                if (!repeating) {
                    workspace.quickPhoto();
                }
            }
            case KeyInput.KEY_C -> {
                // Plain Ctrl+C is left alone: it copies text in a box.
                if (shift && !repeating) {
                    workspace.copyPicture();
                } else {
                    return false;
                }
            }
            case KeyInput.KEY_L -> {
                if (!repeating) {
                    workspace.toggleLockSelected();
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
            case KeyInput.KEY_G -> workspace.toggleGuide();
            case KeyInput.KEY_H -> workspace.toggleLightShapes();
            case KeyInput.KEY_T -> workspace.toggleTripod();
            case KeyInput.KEY_P -> workspace.toggleFlatView();
            case KeyInput.KEY_COMMA -> workspace.rollCamera(-Workspace.ROLL_STEP_DEGREES);
            case KeyInput.KEY_PERIOD -> workspace.rollCamera(Workspace.ROLL_STEP_DEGREES);
            case KeyInput.KEY_R -> workspace.levelCamera();
            case KeyInput.KEY_F1 -> workspace.showShortcuts();
            case KeyInput.KEY_F -> workspace.focusOnSelected();
            case KeyInput.KEY_TAB -> workspace.toggleDocks();
            case KeyInput.KEY_LBRACKET -> workspace.stepAperture(-1);
            case KeyInput.KEY_RBRACKET -> workspace.stepAperture(1);
            case KeyInput.KEY_MINUS -> workspace.stepFocalLength(-1);
            case KeyInput.KEY_EQUALS -> workspace.stepFocalLength(1);
            case KeyInput.KEY_0 -> workspace.showCamera(null);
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

    private static int viewNumber(int key) {
        return key >= KeyInput.KEY_1 && key <= KeyInput.KEY_9 ? key - KeyInput.KEY_1 : -1;
    }

    @Override
    public void onMouseButtonEvent(MouseButtonEvent event) {
        if (event.isReleased()) {
            workspace.noteActivity();
        }
    }
}
