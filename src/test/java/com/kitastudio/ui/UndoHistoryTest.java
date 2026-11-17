package com.kitastudio.ui;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import org.junit.jupiter.api.Test;

class UndoHistoryTest {

    @Test
    void stepsBackAndForward() {
        UndoHistory history = new UndoHistory();
        history.reset("a");
        history.record("b");
        history.record("c");

        assertEquals("b", history.undo());
        assertEquals("a", history.undo());
        assertNull(history.undo());
        assertEquals("b", history.redo());
        assertEquals("c", history.redo());
        assertNull(history.redo());
    }

    @Test
    void sameStateIsNotAStep() {
        UndoHistory history = new UndoHistory();
        history.reset("a");
        history.record("a");

        assertNull(history.undo());
    }

    @Test
    void newChangeAfterUndoDropsRedo() {
        UndoHistory history = new UndoHistory();
        history.reset("a");
        history.record("b");
        history.undo();
        history.record("x");

        assertNull(history.redo());
        assertEquals("a", history.undo());
    }

    @Test
    void openingASceneForgetsEarlierSteps() {
        UndoHistory history = new UndoHistory();
        history.reset("a");
        history.record("b");
        history.reset("opened");

        assertNull(history.undo());
    }
}
