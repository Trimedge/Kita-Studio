package com.kitastudio.ui;

import java.util.ArrayDeque;
import java.util.Deque;

/**
 * Undo and redo as a list of scene snapshots (scene.json text without the camera's position).
 * See docs/wiki/architecture.md, "Undo and redo".
 */
final class UndoHistory {

    // Enough for a working session; each step is a few kilobytes of text.
    private static final int LIMIT = 100;

    private final Deque<String> undoSteps = new ArrayDeque<>();
    private final Deque<String> redoSteps = new ArrayDeque<>();
    private String current;

    /** Starts over from {@code state}, for example after opening a scene. */
    void reset(String state) {
        undoSteps.clear();
        redoSteps.clear();
        current = state;
    }

    /** Remembers {@code state} as a new step if it differs from the last one; a new step clears redo. */
    void record(String state) {
        if (state.equals(current)) {
            return;
        }
        undoSteps.push(current);
        if (undoSteps.size() > LIMIT) {
            undoSteps.removeLast();
        }
        redoSteps.clear();
        current = state;
    }

    /** The state to go back to, or null if there is none. */
    String undo() {
        if (undoSteps.isEmpty()) {
            return null;
        }
        redoSteps.push(current);
        current = undoSteps.pop();
        return current;
    }

    /** The state to go forward to, or null if there is none. */
    String redo() {
        if (redoSteps.isEmpty()) {
            return null;
        }
        undoSteps.push(current);
        current = redoSteps.pop();
        return current;
    }

    /** Replaces the current step with what restoring it really gave (a missing file may have been skipped). */
    void settle(String state) {
        current = state;
    }
}
