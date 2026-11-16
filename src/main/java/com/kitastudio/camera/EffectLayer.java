package com.kitastudio.camera;

import com.jme3.post.Filter;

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
