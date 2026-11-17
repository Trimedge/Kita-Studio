package com.kitastudio.camera;

import com.jme3.asset.AssetManager;
import com.jme3.math.ColorRGBA;
import com.jme3.math.FastMath;
import com.jme3.post.Filter;
import com.jme3.post.FilterPostProcessor;
import com.jme3.post.filters.BloomFilter;
import com.jme3.post.filters.CartoonEdgeFilter;
import com.jme3.post.filters.CrossHatchFilter;
import com.jme3.post.filters.FXAAFilter;
import com.jme3.post.filters.FogFilter;
import com.jme3.post.filters.PosterizationFilter;
import com.jme3.post.filters.RadialBlurFilter;
import com.jme3.post.ssao.SSAOFilter;
import com.jme3.post.SceneProcessor;
import com.jme3.renderer.RenderManager;
import com.jme3.renderer.ViewPort;
import com.jme3.shadow.AbstractShadowFilter;
import com.kitastudio.lights.PhotoUnits;
import com.kitastudio.lights.ShadowHost;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Everything done to the picture after the 3D scene is drawn, like a camera's processing:
 * shadows, exposure and white balance, edge smoothing, and the effect layers.
 *
 * The engine applies these as a list of filters, in order. Whenever something changes the list is
 * rebuilt: shadows first (they belong to the scene), then the visible layers from the bottom of the
 * stack to the top, with exposure and white balance before the first colour look, and edge smoothing
 * before the first layer that makes its own pixel pattern.
 */
public class PostProcessing implements ShadowHost {

    public static final float DEFAULT_WHITE_BALANCE = 5500f;
    public static final float DEFAULT_STRENGTH = 0.5f;
    // The mode number for colour filters in MatDefs/Effects/Effect.frag.
    private static final int COLOUR_FILTER_MODE = 10;

    private final AssetManager assetManager;
    // Replaced by a fresh one whenever the view changes (see changeView).
    private FilterPostProcessor processor;
    private final RenderManager renderManager;
    private final ViewPort viewPort;
    private final List<AbstractShadowFilter<?>> shadows = new ArrayList<>();
    // The effect layers, bottom first: the first one is applied first, the last one ends up on top.
    private final List<EffectLayer> layers = new ArrayList<>();
    private final ShaderEffectFilter grade = new ShaderEffectFilter("Exposure and white balance", 0);
    private final FXAAFilter antiAliasing = new FXAAFilter();
    private boolean antiAliasingOn = true;
    private float exposure;
    private float whiteBalance = DEFAULT_WHITE_BALANCE;
    // Reused when white balance changes.
    private final ColorRGBA neutral = new ColorRGBA();
    private final ColorRGBA lightColour = new ColorRGBA();

    public PostProcessing(AssetManager assetManager, RenderManager renderManager, ViewPort viewPort) {
        this.assetManager = assetManager;
        this.processor = new FilterPostProcessor(assetManager);
        this.renderManager = renderManager;
        this.viewPort = viewPort;
        viewPort.addProcessor(processor);
        rebuild();
    }

    // ----- Shadows (called by the lights part through ShadowHost) -----

    @Override
    public void addShadow(AbstractShadowFilter<?> shadow) {
        shadows.add(shadow);
        rebuild();
    }

    @Override
    public void removeShadow(AbstractShadowFilter<?> shadow) {
        shadows.remove(shadow);
        rebuild();
    }

    // ----- Exposure and white balance -----

    public float getExposure() {
        return exposure;
    }

    /** Exposure compensation in stops (EV): +1 is twice as bright, -1 half as bright. */
    public void setExposure(float stops) {
        exposure = stops;
        updateGrade();
    }

    public float getWhiteBalance() {
        return whiteBalance;
    }

    /**
     * White balance in Kelvin, as on a camera: set it to the colour of the light and that light looks white.
     * Lower values make the picture cooler (bluer), higher values warmer.
     */
    public void setWhiteBalance(float kelvin) {
        whiteBalance = kelvin;
        updateGrade();
    }

    // ----- Effect layers -----

    /** The layers, bottom first: the first is applied first, the last ends up on top. */
    public List<EffectLayer> getLayers() {
        return Collections.unmodifiableList(layers);
    }

    /** Puts a new layer with {@code effect} on top of the stack. */
    public EffectLayer addEffect(Effect effect) {
        Filter filter = effect.getShaderMode() >= 0
                ? new ShaderEffectFilter(effect.getDisplayName(), effect.getShaderMode())
                : createEngineFilter(effect);
        return addLayer(new EffectLayer(effect, null, DEFAULT_STRENGTH, filter));
    }

    /** Puts a new colour filter layer on top of the stack. */
    public EffectLayer addColourFilter(ColourFilter colourFilter) {
        Filter filter = new ShaderEffectFilter("Colour filter", COLOUR_FILTER_MODE);
        return addLayer(new EffectLayer(null, colourFilter, DEFAULT_STRENGTH, filter));
    }

    public void removeLayer(EffectLayer layer) {
        layers.remove(layer);
        rebuild();
    }

    /** Takes every layer away. */
    public void clearLayers() {
        layers.clear();
        rebuild();
    }

    /** Moves a layer to {@code index} in the stack (0 is the bottom). */
    public void moveLayer(EffectLayer layer, int index) {
        if (layers.remove(layer)) {
            layers.add(Math.max(0, Math.min(layers.size(), index)), layer);
            rebuild();
        }
    }

    public void setVisible(EffectLayer layer, boolean visible) {
        layer.setVisible(visible);
        rebuild();
    }

    /** How strongly a layer is applied, from 0 to 1. */
    public void setStrength(EffectLayer layer, float strength) {
        layer.setStrength(FastMath.clamp(strength, 0f, 1f));
        applySettings(layer);
    }

    /**
     * Changes the colour of a colour filter layer. Switching to CUSTOM starts the layer's own colour
     * from the preset it had, so the wheel opens on the colour the user was already looking at.
     */
    public void setColourFilter(EffectLayer layer, ColourFilter colourFilter) {
        if (layer.isColourFilter()) {
            if (colourFilter == ColourFilter.CUSTOM && layer.getColourFilter() != ColourFilter.CUSTOM) {
                layer.setCustomColour(layer.getFilterColour());
            }
            layer.setColourFilter(colourFilter);
            applySettings(layer);
        }
    }

    /** Sets the colour of a CUSTOM colour filter layer; cheap enough to call on every drag of the wheel. */
    public void setCustomColour(EffectLayer layer, ColorRGBA colour) {
        if (layer.getColourFilter() == ColourFilter.CUSTOM) {
            layer.setCustomColour(colour);
            applySettings(layer);
        }
    }

    private EffectLayer addLayer(EffectLayer layer) {
        layers.add(layer);
        applySettings(layer);
        rebuild();
        return layer;
    }

    /**
     * Moves or resizes the 3D view, or points it at another picture: {@code applyViewArea} should set the
     * camera's new view rectangle (and the view's new target, if any).
     *
     * The engine's post-processing reads the view rectangle and target only when it first starts, and puts
     * the old rectangle back whenever it is reshaped. So it is taken out of the view, the change is applied,
     * and a fresh one with the same filters is put in its place and started. Processors that came after it
     * (the exporter) go back after it too, so they keep seeing the finished picture. Starting it also
     * resets the lens's picture shape, so set the focal length again afterwards.
     */
    public void changeView(Runnable applyViewArea) {
        List<SceneProcessor> fromHere = new ArrayList<>();
        boolean found = false;
        for (SceneProcessor each : viewPort.getProcessors()) {
            found |= each == processor;
            if (found) {
                fromHere.add(each);
            }
        }
        for (SceneProcessor each : fromHere) {
            viewPort.removeProcessor(each);
        }
        applyViewArea.run();

        processor = new FilterPostProcessor(assetManager);
        rebuild();
        fromHere.set(0, processor);
        for (SceneProcessor each : fromHere) {
            viewPort.addProcessor(each);
        }
        processor.initialize(renderManager, viewPort);
    }

    /** Edge smoothing, set from the quality setting. */
    public void setAntiAliasing(boolean on) {
        if (antiAliasingOn != on) {
            antiAliasingOn = on;
            rebuild();
        }
    }

    // ----- Building the filter list -----

    private void rebuild() {
        processor.removeAllFilters();
        for (AbstractShadowFilter<?> shadow : shadows) {
            processor.addFilter(shadow);
        }
        boolean gradeAdded = false;
        boolean smoothingAdded = false;
        for (EffectLayer layer : layers) {
            if (!layer.isVisible()) {
                continue;
            }
            // Exposure and white balance go before the colour looks (black & white, filters...),
            // and before edge smoothing.
            if (!gradeAdded && (layer.isColourLook() || layer.isFinishing())) {
                processor.addFilter(grade);
                gradeAdded = true;
            }
            // Edge smoothing goes before layers that make their own pixel patterns.
            if (!smoothingAdded && layer.isFinishing()) {
                addSmoothing();
                smoothingAdded = true;
            }
            processor.addFilter(layer.filter);
        }
        if (!gradeAdded) {
            processor.addFilter(grade);
        }
        if (!smoothingAdded) {
            addSmoothing();
        }
    }

    private void addSmoothing() {
        if (antiAliasingOn) {
            processor.addFilter(antiAliasing);
        }
    }

    private static Filter createEngineFilter(Effect effect) {
        return switch (effect) {
            case AMBIENT_OCCLUSION -> new SSAOFilter(0.6f, 2f, 0.25f, 0.1f);
            case HAZE -> new FogFilter(new ColorRGBA(0.85f, 0.87f, 0.9f, 1f), 1f, 30f);
            case BLOOM -> new BloomFilter(BloomFilter.GlowMode.Scene);
            case OUTLINE -> new CartoonEdgeFilter();
            case CROSS_HATCH -> new CrossHatchFilter();
            case POSTERIZE -> new PosterizationFilter(8);
            case ZOOM_BLUR -> new RadialBlurFilter(1f, 1f);
            default -> throw new IllegalStateException("No engine filter for " + effect);
        };
    }

    // Turns the layer's 0..1 strength (and colour) into the settings its filter understands.
    private void applySettings(EffectLayer layer) {
        float s = layer.getStrength();
        Filter filter = layer.filter;
        if (filter instanceof ShaderEffectFilter shaderEffect) {
            shaderEffect.setStrength(s);
            if (layer.isColourFilter()) {
                applyColour(layer.getFilterColour(), shaderEffect);
            }
            return;
        }
        switch (layer.getEffect()) {
            case AMBIENT_OCCLUSION -> ((SSAOFilter) filter).setIntensity(0.5f + s * 4f);
            case HAZE -> ((FogFilter) filter).setFogDensity(0.2f + s * 2.5f);
            case BLOOM -> {
                BloomFilter bloom = (BloomFilter) filter;
                bloom.setBloomIntensity(0.5f + s * 3f);
                // Lower cut-off: more of the picture counts as "bright" and glows.
                bloom.setExposureCutOff(0.6f - s * 0.4f);
            }
            case OUTLINE -> ((CartoonEdgeFilter) filter).setEdgeWidth(0.5f + s * 2.5f);
            case CROSS_HATCH -> ((CrossHatchFilter) filter).setLineDistance(10f - s * 6f);
            case POSTERIZE -> ((PosterizationFilter) filter).setNumColors(Math.round(16 - s * 13));
            case ZOOM_BLUR -> ((RadialBlurFilter) filter).setSampleStrength(0.3f + s * 2.2f);
            default -> {
            }
        }
    }

    // A filter multiplies each colour channel by its own colour. Dividing by the colour's brightness
    // gives back the light a real filter would hold back, so only the tint changes.
    private static void applyColour(ColorRGBA colour, ShaderEffectFilter filter) {
        float level = Math.max(0.01f, 0.2126f * colour.r + 0.7152f * colour.g + 0.0722f * colour.b);
        filter.setColorScale(colour.r / level, colour.g / level, colour.b / level);
    }

    // Exposure scales all colours by 2 to the power of the stops. White balance divides by the colour of
    // the light it is set for, so that light comes out neutral; the result is scaled back to the same
    // overall brightness, so white balance only changes the tint.
    private void updateGrade() {
        float brightness = PhotoUnits.stopsToMultiplier(exposure);
        PhotoUnits.kelvinToColor(DEFAULT_WHITE_BALANCE, neutral);
        PhotoUnits.kelvinToColor(whiteBalance, lightColour);
        float red = neutral.r / Math.max(lightColour.r, 0.01f);
        float green = neutral.g / Math.max(lightColour.g, 0.01f);
        float blue = neutral.b / Math.max(lightColour.b, 0.01f);
        float level = 0.2126f * red + 0.7152f * green + 0.0722f * blue;
        grade.setColorScale(brightness * red / level, brightness * green / level, brightness * blue / level);
    }
}
