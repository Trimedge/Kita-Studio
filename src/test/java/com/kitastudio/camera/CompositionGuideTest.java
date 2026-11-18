package com.kitastudio.camera;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class CompositionGuideTest {

    @Test
    void spiralStaysInTheFrameAsOneUnbrokenLine() {
        for (float aspect : new float[] {16f / 9f, 1f, 9f / 16f}) {
            float[] lines = CompositionGuide.GOLDEN_SPIRAL.lines(0, aspect);
            assertTrue(lines.length > 4 * 50);
            for (float value : lines) {
                assertTrue(value >= -1e-4f && value <= 1f + 1e-4f, "outside the frame: " + value);
            }
            for (int at = 4; at < lines.length; at += 4) {
                assertEquals(lines[at - 2], lines[at], 1e-4f, "gap in the spiral at line " + at / 4);
                assertEquals(lines[at - 1], lines[at + 1], 1e-4f, "gap in the spiral at line " + at / 4);
            }
        }
    }

    @Test
    void goldenTrianglesMeetTheDiagonalAtRightAnglesOnScreen() {
        for (float aspect : new float[] {3f / 2f, 2.39f, 4f / 5f}) {
            float[] lines = CompositionGuide.GOLDEN_TRIANGLES.lines(0, aspect);
            // In screen proportions the diagonal runs (aspect, 1); each other line must be at right angles to it.
            for (int at = 4; at < lines.length; at += 4) {
                float dx = (lines[at + 2] - lines[at]) * aspect;
                float dy = lines[at + 3] - lines[at + 1];
                assertEquals(0f, dx * aspect + dy, 1e-4f);
            }
        }
    }

    @Test
    void turningMirrorsTheGuide() {
        float[] plain = CompositionGuide.GOLDEN_SPIRAL.lines(0, 1.5f);
        float[] mirrored = CompositionGuide.GOLDEN_SPIRAL.lines(1, 1.5f);
        assertEquals(1f - plain[0], mirrored[0], 1e-5f);
        assertEquals(plain[1], mirrored[1], 1e-5f);
    }
}
