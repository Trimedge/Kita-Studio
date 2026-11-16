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
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/**
 * Everything done to the picture after the 3D scene is drawn, like a camera's processing:
 * shadows, exposure and white balance, edge smoothing, and the picture effects.
 *
 * The engine applies these as a list of filters, in order. Whenever something changes the list is
 * rebuilt: shadows first (they belong to the scene), then the effects in the order the user arranged
 * them, with exposure and white balance before the first colour look, and edge smoothing before the
 * first effect that makes its own pixel pattern.
 */
public class PostProcessing implements ShadowHost {

    public static final float DEFAULT_WHITE_BALANCE = 5500f;
    public static final float DEFAULT_STRENGTH = 0.5f;

    private final AssetManager assetManager;
    // Replaced by a fresh one whenever the view changes (see changeView).
    private FilterPostProcessor processor;
    private final RenderManager renderManager;
    private final ViewPort viewPort;
    private final List<AbstractShadowFilter<?>> shadows = new ArrayList<>();
    // Filters are made the first time an effect is switched on, then kept for reuse.
    private final Map<Effect, Filter> filters = new EnumMap<>(Effect.class);
    private final Map<Effect, Float> strengths = new EnumMap<>(Effect.class);
    private final Map<Effect, Boolean> enabled = new EnumMap<>(Effect.class);
    // The order effects are applied in. Order matters: black & white then sepia is not sepia then black & white.
    private final List<Effect> order = new ArrayList<>(List.of(Effect.values()));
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
        for (Effect effect : Effect.values()) {
            strengths.put(effect, DEFAULT_STRENGTH);
            enabled.put(effect, false);
        }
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

    // ----- Picture effects -----

    public boolean isEnabled(Effect effect) {
        return enabled.get(effect);
    }

    public void setEnabled(Effect effect, boolean on) {
        enabled.put(effect, on);
        rebuild();
    }

    public float getStrength(Effect effect) {
        return strengths.get(effect);
    }

    /** How strongly an effect is applied, from 0 to 1. */
    public void setStrength(Effect effect, float strength) {
        strengths.put(effect, FastMath.clamp(strength, 0f, 1f));
        Filter filter = filters.get(effect);
        if (filter != null) {
            applyStrength(effect, filter);
        }
    }

    /** Switches every effect off. */
    public void clearEffects() {
        for (Effect effect : Effect.values()) {
            enabled.put(effect, false);
        }
        rebuild();
    }

    /** Every effect, in the order they are applied to the picture. */
    public List<Effect> getEffectOrder() {
        return Collections.unmodifiableList(order);
    }

    /** Moves an effect earlier (negative {@code steps}) or later in the order, stopping at either end. */
    public void moveEffect(Effect effect, int steps) {
        int from = order.indexOf(effect);
        int to = Math.max(0, Math.min(order.size() - 1, from + steps));
        if (to != from) {
            order.remove(from);
            order.add(to, effect);
            rebuild();
        }
    }

    /**
     * Puts the effects in the given order, for example from a saved scene. Effects missing from
     * {@code wanted} keep their usual place at the end, so older scenes still get every effect.
     */
    public void setEffectOrder(List<Effect> wanted) {
        order.clear();
        for (Effect effect : wanted) {
            if (!order.contains(effect)) {
                order.add(effect);
            }
        }
        for (Effect effect : Effect.values()) {
            if (!order.contains(effect)) {
                order.add(effect);
            }
        }
        rebuild();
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
        for (Effect effect : order) {
            // Exposure and white balance go before the colour looks (black & white, sepia...).
            if (!gradeAdded && effect.getShaderMode() >= 0) {
                processor.addFilter(grade);
                gradeAdded = true;
            }
            // Edge smoothing goes before effects that make their own pixel patterns.
            if (!smoothingAdded && effect.isFinishing()) {
                addSmoothing();
                smoothingAdded = true;
            }
            if (enabled.get(effect)) {
                processor.addFilter(filterFor(effect));
            }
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

    private Filter filterFor(Effect effect) {
        Filter filter = filters.get(effect);
        if (filter == null) {
            filter = createFilter(effect);
            filters.put(effect, filter);
            applyStrength(effect, filter);
        }
        return filter;
    }

    private Filter createFilter(Effect effect) {
        if (effect.getShaderMode() >= 0) {
            return new ShaderEffectFilter(effect.getDisplayName(), effect.getShaderMode());
        }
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

    // Turns the 0..1 strength into the setting each filter understands.
    private void applyStrength(Effect effect, Filter filter) {
        float s = strengths.get(effect);
        if (filter instanceof ShaderEffectFilter shaderEffect) {
            shaderEffect.setStrength(s);
            return;
        }
        switch (effect) {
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
