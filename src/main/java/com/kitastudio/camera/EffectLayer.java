package com.kitastudio.camera;

import com.jme3.post.Filter;
import com.jme3.math.ColorRGBA;

/**
 * One layer in the stack of picture effects: either an effect (bloom, sepia, halftone...) or a
 * colour filter. Layers work like layers in a photo editor: each one is applied on top of the
 * picture the layers below it made, and the same effect may be stacked more than once.
 *
 * Other parts of the program only read a layer; changes go through {@link PostProcessing},
 * which keeps the engine filter in step (like {@code StudioLight} and {@code Lights}).
 */
public final class EffectLayer {

    // Exactly one of these is set.
    private final Effect effect;
    private ColourFilter colourFilter;
    // The colour of a CUSTOM colour filter; a pink to start with, so the first pick visibly tints.
    private final ColorRGBA customColour = new ColorRGBA(1.00f, 0.62f, 0.80f, 1f);
    private float strength;
    private boolean visible = true;

    // The engine filter that draws this layer; each layer has its own, so stacked copies work.
    final Filter filter;

    EffectLayer(Effect effect, ColourFilter colourFilter, float strength, Filter filter) {
        this.effect = effect;
        this.colourFilter = colourFilter;
        this.strength = strength;
        this.filter = filter;
    }

    /** True for a colour filter layer, false for an effect layer. */
    public boolean isColourFilter() {
        return colourFilter != null;
    }

    /** The effect, or null for a colour filter layer. */
    public Effect getEffect() {
        return effect;
    }

    /** The colour filter, or null for an effect layer. */
    public ColourFilter getColourFilter() {
        return colourFilter;
    }

    /** The colour this filter layer lets through: the preset's, or the layer's own for CUSTOM. */
    public ColorRGBA getFilterColour() {
        return colourFilter == ColourFilter.CUSTOM ? customColour : colourFilter.getColour();
    }

    public String getName() {
        return isColourFilter() ? colourFilter.getDisplayName() : effect.getDisplayName();
    }

    public String getDescription() {
        return isColourFilter() ? colourFilter.getDescription() : effect.getDescription();
    }

    /** How strongly the layer is applied, from 0 to 1. */
    public float getStrength() {
        return strength;
    }

    /** A hidden layer stays in the stack but is not applied, like a hidden layer in a photo editor. */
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

    void setVisible(boolean visible) {
        this.visible = visible;
    }

    // Colour looks (black & white, sepia, filters...) come after exposure and white balance.
    boolean isColourLook() {
        return isColourFilter() || effect.getShaderMode() >= 0;
    }

    // Pixel-pattern effects come after edge smoothing, which would otherwise blur their pattern away.
    boolean isFinishing() {
        return !isColourFilter() && effect.isFinishing();
    }
}
