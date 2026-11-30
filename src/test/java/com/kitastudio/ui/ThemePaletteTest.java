package com.kitastudio.ui;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class ThemePaletteTest {

    @Test
    void lightKeepsItsOwnTrackAndAccent() {
        ThemePalette light = ThemePalette.light();
        assertEquals(0xB154F9, light.accent);
        assertEquals(0xE4E4E4, light.track);
    }

    @Test
    void darkAndBlackCanvases() {
        assertEquals(0x1C1C1E, ThemePalette.dark().canvas);
        assertEquals(0x000000, ThemePalette.black().canvas);
    }

    @Test
    void customDerivesTheLastColours() {
        ThemePalette theme = ThemePalette.custom("Plum", 0xFFFFFF, 0xFFFFFF, 0x141414, 0x7A7A7A, 0xEEEEEE, 0xB154F9);
        assertEquals(0xF4E7FE, theme.accentTint);
        assertEquals(0xCE94FB, theme.accentFill);
        assertEquals(0xDCDCDC, theme.track);
        assertEquals(0x3E3E3E, theme.primaryHover);
        assertEquals(0xDBB2FC, theme.primaryHoverText);
    }

    @Test
    void hoverTextStaysReadableOnThePrimaryButton() {
        for (ThemePalette theme : new ThemePalette[] {ThemePalette.light(), ThemePalette.dark(), ThemePalette.black()}) {
            double text = ThemePalette.relativeLuminance(theme.primaryHoverText);
            double fill = ThemePalette.relativeLuminance(theme.ink);
            double contrast = (Math.max(text, fill) + 0.05) / (Math.min(text, fill) + 0.05);
            assertTrue(contrast >= 3.0, theme.id + " contrast " + contrast);
        }
    }

    @Test
    void luminanceSplitsLightFromDarkChrome() {
        assertTrue(ThemePalette.relativeLuminance(0xF2F2F2) >= 0.4);
        assertTrue(ThemePalette.relativeLuminance(0x1C1C1E) < 0.4);
    }

    @Test
    void segmentedSwitchReadsRaisedOnEveryTheme() {
        for (ThemePalette theme : new ThemePalette[] {ThemePalette.light(), ThemePalette.dark(), ThemePalette.black()}) {
            double track = ThemePalette.relativeLuminance(theme.track);
            double label = ThemePalette.relativeLuminance(theme.muted);
            double contrast = (Math.max(label, track) + 0.05) / (Math.min(label, track) + 0.05);
            assertTrue(ThemePalette.relativeLuminance(theme.raised) > track, theme.id + " raised");
            assertTrue(track <= ThemePalette.relativeLuminance(theme.surface), theme.id + " track");
            assertTrue(contrast >= 3.0, theme.id + " label contrast " + contrast);
        }
    }

    @Test
    void darkThemesSinkTheTrackIntoTheCanvas() {
        assertEquals(ThemePalette.dark().canvas, ThemePalette.dark().track);
        assertEquals(ThemePalette.dark().soft, ThemePalette.dark().raised);
        assertEquals(0x000000, ThemePalette.black().track);
        assertEquals(0xFFFFFF, ThemePalette.light().raised);
        assertTrue(ThemePalette.dark().isDark());
        assertTrue(ThemePalette.black().isDark());
        assertTrue(!ThemePalette.light().isDark());
    }
}
