package com.kitastudio.lights;

import com.jme3.math.ColorRGBA;

/** What a reflector is covered with: how strongly it bounces and in what colour. */
public enum ReflectorSurface {
    // 6600 K is pure white in PhotoUnits, so no tint.
    WHITE("White", 1f, 6600f, 0.95f, 0.95f, 0.95f),
    // About two-thirds of a stop stronger than white.
    SILVER("Silver", 1.6f, 6600f, 0.72f, 0.75f, 0.80f),
    GOLD("Gold", 1.3f, 3400f, 0.95f, 0.72f, 0.25f);

    private final String displayName;
    private final float strength;
    private final float kelvin;
    // Plain floats: a shared ColorRGBA could be changed by a caller.
    private final float markerR;
    private final float markerG;
    private final float markerB;

    ReflectorSurface(String displayName, float strength, float kelvin,
                     float markerR, float markerG, float markerB) {
        this.displayName = displayName;
        this.strength = strength;
        this.kelvin = kelvin;
        this.markerR = markerR;
        this.markerG = markerG;
        this.markerB = markerB;
    }

    public String getDisplayName() {
        return displayName;
    }

    float getStrength() {
        return strength;
    }

    float getKelvin() {
        return kelvin;
    }

    public void markerColour(ColorRGBA store) {
        store.set(markerR, markerG, markerB, 1f);
    }
}
