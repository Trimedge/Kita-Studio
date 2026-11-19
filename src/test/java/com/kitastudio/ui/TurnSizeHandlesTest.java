package com.kitastudio.ui;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.jme3.math.FastMath;
import com.jme3.math.Vector3f;
import org.junit.jupiter.api.Test;

class TurnSizeHandlesTest {

    @Test
    void crossingTheBackOfTheCircleIsASmallStep() {
        // The pointer going from just under +180° to just past -180° has moved a little, not almost a full turn back.
        float before = FastMath.PI - 0.1f;
        float after = -FastMath.PI + 0.1f;
        assertEquals(0.2f, TurnSizeHandles.wrapRadians(after - before), 1e-4f);
        assertEquals(-FastMath.HALF_PI, TurnSizeHandles.wrapRadians(1.5f * FastMath.PI), 1e-4f);
    }

    @Test
    void keepsTheTurnWithinTheScrubbersRange() {
        assertEquals(-170f, TurnSizeHandles.wrapDegrees(190f), 1e-4f);
        assertEquals(-180f, TurnSizeHandles.wrapDegrees(-180f), 1e-4f);
        assertEquals(-180f, TurnSizeHandles.wrapDegrees(540f), 1e-4f);
    }

    @Test
    void ringAreaIsPositiveCounterClockwise() {
        Vector3f[] square = {new Vector3f(0, 0, 0), new Vector3f(1, 0, 0), new Vector3f(1, 1, 0),
            new Vector3f(0, 1, 0)};
        assertEquals(1f, TurnSizeHandles.ringArea(square, 4), 1e-6f);
        Vector3f[] reversed = {square[3], square[2], square[1], square[0]};
        assertEquals(-1f, TurnSizeHandles.ringArea(reversed, 4), 1e-6f);
    }
}
