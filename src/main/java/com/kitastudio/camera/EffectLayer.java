package com.kitastudio.camera;

import com.jme3.post.Filter;
import com.jme3.math.ColorRGBA;

/** One effect-stack layer; changes go through {@link PostProcessing}. */
public final class EffectLayer {

    // Exactly one of these is set.
    private final Effect effect;
    private ColourFilter colourFilter;
    // Pink to start with, so the first pick visibly tints.
    private final ColorRGBA customColour = new ColorRGBA(1.00f, 0.62f, 0.80f, 1f);
    private float strength;
    private boolean visible = true;
    // In the units and order of Effect.getSettings().
    private final float[] settings;

    // One per layer, so stacked copies work.
    final Filter filter;

    EffectLayer(Effect effect, ColourFilter colourFilter, float strength, Filter filter) {
        this.effect = effect;
        this.colourFilter = colourFilter;
        this.strength = strength;
        this.filter = filter;
        int count = effect == null ? 0 : effect.getSettings().size();
        this.settings = new float[count];
        for (int i = 0; i < count; i++) {
            settings[i] = effect.getSettings().get(i).defaultValue();
        }
    }

    public boolean isColourFilter() {
        return colourFilter != null;
    }

    public Effect getEffect() {
        return effect;
    }

    public ColourFilter getColourFilter() {
        return colourFilter;
    }

    public ColorRGBA getFilterColour() {
        return colourFilter == ColourFilter.CUSTOM ? customColour : colourFilter.getColour();
    }

    public String getName() {
        return isColourFilter() ? colourFilter.getDisplayName() : effect.getDisplayName();
    }

    public String getDescription() {
        return isColourFilter() ? colourFilter.getDescription() : effect.getDescription();
    }

    public float getStrength() {
        return strength;
    }

    public float getSetting(int index) {
        return settings[index];
    }

    public int getSettingCount() {
        return settings.length;
    }

    public boolean isVisible() {
        return visible;
    }

    void setColourFilter(ColourFilter colourFilter) {
        this.colourFilter = colourFilter;
    }

    void setCustomColour(ColorRGBA colour) {
        // Copied, so the caller can keep reusing its own colour object while dragging.
        customColour.set(colour.r, colour.g, colour.b, 1f);
    }

    void setStrength(float strength) {
        this.strength = strength;
    }

    void setSetting(int index, float value) {
        settings[index] = value;
    }

    void setVisible(boolean visible) {
        this.visible = visible;
    }

    // Come after exposure and white balance.
    boolean isColourLook() {
        return isColourFilter() || effect.getShaderMode() >= 0;
    }

    // After edge smoothing, which would blur their pattern away.
    boolean isFinishing() {
        return !isColourFilter() && effect.isFinishing();
    }
}
