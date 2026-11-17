package com.kitastudio.camera;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;

import org.junit.jupiter.api.Test;

class AspectRatioTest {

    @Test
    void refusesSidesOutOfRangeOrTooThin() {
        assertNotNull(AspectRatio.checkCustom(0f, 1f));
        assertNotNull(AspectRatio.checkCustom(101f, 1f));
        assertNotNull(AspectRatio.checkCustom(Float.NaN, 1f));
        assertNotNull(AspectRatio.checkCustom(11f, 1f));
    }

    @Test
    void acceptsUsableShapes() {
        assertNull(AspectRatio.checkCustom(2.39f, 1f));
        assertNull(AspectRatio.checkCustom(10f, 1f));
    }

    @Test
    void namesShapesAsWidthToHeight() {
        assertEquals("7:5", AspectRatio.custom(7f, 5f).getDisplayName());
        assertEquals("2.39:1", AspectRatio.CINEMA.getDisplayName());
    }

    @Test
    void fitsUprightShapeInWideArea() {
        assertArrayEquals(new float[] {546.875f, 0f, 506.25f, 900f}, AspectRatio.STORY.fit(1600f, 900f), 0.01f);
    }

    @Test
    void findsPresetsByTheirSavedName() {
        assertSame(AspectRatio.WIDE, AspectRatio.preset("WIDE"));
        assertNull(AspectRatio.preset("CUSTOM"));
        assertNull(AspectRatio.preset(null));
    }
}
