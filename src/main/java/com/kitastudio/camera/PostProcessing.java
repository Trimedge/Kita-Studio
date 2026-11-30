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
import com.kitastudio.lights.Lights;
import com.kitastudio.lights.PhotoUnits;
import com.kitastudio.lights.ShadowHost;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** Everything done to the picture after the 3D scene is drawn. */
public class PostProcessing implements ShadowHost {

    public static final float DEFAULT_WHITE_BALANCE = 5500f;
    public static final float DEFAULT_STRENGTH = 0.5f;
    // Matches the mode in MatDefs/Effects/Effect.frag.
    private static final int COLOUR_FILTER_MODE = 10;
    private static final int LUT_MODE = 11;

    private final AssetManager assetManager;
    // Replaced on every view change (see changeView).
    private FilterPostProcessor processor;
    private final RenderManager renderManager;
    private final ViewPort viewPort;
    private final List<AbstractShadowFilter<?>> shadows = new ArrayList<>();
    private final List<EffectLayer> layers = new ArrayList<>();
    private final ShaderEffectFilter grade = new ShaderEffectFilter("Exposure, white balance and tone", 0);
    private final FXAAFilter antiAliasing = new FXAAFilter();
    private final LensBlurFilter lensBlur = new LensBlurFilter();
    private boolean antiAliasingOn = true;
    private boolean flat;
    private float exposure;
    private float whiteBalance = DEFAULT_WHITE_BALANCE;
    // Indexed by ToneControl.ordinal().
    private final float[] tone = new float[ToneControl.values().length];
    private final ColorRGBA neutral = new ColorRGBA();
    private final ColorRGBA lightColour = new ColorRGBA();
    // Set once the lights exist.
    private Lights flareLights;

    public PostProcessing(AssetManager assetManager, RenderManager renderManager, ViewPort viewPort) {
        this.assetManager = assetManager;
        this.processor = new FilterPostProcessor(assetManager);
        this.renderManager = renderManager;
        this.viewPort = viewPort;
        viewPort.addProcessor(processor);
        rebuild();
    }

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

    /** The lights are made after the picture processing, hence a setter. */
    public void setFlareLights(Lights lights) {
        flareLights = lights;
    }

    public float getExposure() {
        return exposure;
    }

    /** In stops (EV). */
    public void setExposure(float stops) {
        exposure = stops;
        updateGrade();
    }

    public float getWhiteBalance() {
        return whiteBalance;
    }

    /** In Kelvin; lower is cooler. */
    public void setWhiteBalance(float kelvin) {
        whiteBalance = kelvin;
        updateGrade();
    }

    public float getTone(ToneControl control) {
        return tone[control.ordinal()];
    }

    public void setTone(ToneControl control, float value) {
        tone[control.ordinal()] = FastMath.clamp(value, ToneControl.MIN, ToneControl.MAX);
        grade.setTone(tone[ToneControl.CONTRAST.ordinal()] / 100f, tone[ToneControl.HIGHLIGHTS.ordinal()] / 100f,
                tone[ToneControl.SHADOWS.ordinal()] / 100f, tone[ToneControl.WHITES.ordinal()] / 100f,
                tone[ToneControl.BLACKS.ordinal()] / 100f);
    }

    /** Bottom first. */
    public List<EffectLayer> getLayers() {
        return Collections.unmodifiableList(layers);
    }

    public EffectLayer addEffect(Effect effect) {
        Filter filter = effect.getShaderMode() >= 0
                ? new ShaderEffectFilter(effect.getDisplayName(), effect.getShaderMode())
                : createEngineFilter(effect);
        return addLayer(new EffectLayer(effect, null, null, DEFAULT_STRENGTH, filter));
    }

    public EffectLayer addColourFilter(ColourFilter colourFilter) {
        Filter filter = new ShaderEffectFilter("Colour filter", COLOUR_FILTER_MODE);
        return addLayer(new EffectLayer(null, colourFilter, null, DEFAULT_STRENGTH, filter));
    }

    /** Starts at full strength: a LUT is made to be used as it is. */
    public EffectLayer addLut(LookUpTable lut) {
        ShaderEffectFilter filter = new ShaderEffectFilter("LUT", LUT_MODE);
        filter.setLut(lut);
        return addLayer(new EffectLayer(null, null, lut, 1f, filter));
    }

    public void removeLayer(EffectLayer layer) {
        layers.remove(layer);
        rebuild();
    }

    public void clearLayers() {
        layers.clear();
        rebuild();
    }

    /** 0 is the bottom. */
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

    public void setStrength(EffectLayer layer, float strength) {
        layer.setStrength(FastMath.clamp(strength, 0f, 1f));
        applySettings(layer);
    }

    public void setSetting(EffectLayer layer, int index, float value) {
        if (index < 0 || index >= layer.getSettingCount()) {
            return;
        }
        EffectSetting setting = layer.getEffect().getSettings().get(index);
        layer.setSetting(index, FastMath.clamp(value, setting.min(), setting.max()));
        applySettings(layer);
    }

    /** Switching to CUSTOM starts from the preset's colour, so the wheel opens on what the user saw. */
    public void setColourFilter(EffectLayer layer, ColourFilter colourFilter) {
        if (layer.isColourFilter()) {
            if (colourFilter == ColourFilter.CUSTOM && layer.getColourFilter() != ColourFilter.CUSTOM) {
                layer.setCustomColour(layer.getFilterColour());
            }
            layer.setColourFilter(colourFilter);
            applySettings(layer);
        }
    }

    /** Cheap enough to call on every drag of the wheel. */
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

    /** The engine needs a fresh processor after a view change; set the focal length again after. */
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

    public void setAntiAliasing(boolean on) {
        if (antiAliasingOn != on) {
            antiAliasingOn = on;
            rebuild();
        }
    }

    public void setBlurSamples(int samples) {
        lensBlur.setSamples(samples);
    }

    void setLens(float focalLength, float aperture, float focusDistance) {
        lensBlur.setLens(focalLength, aperture, focusDistance);
    }

    /** Flat view has no perspective depth: blur and the depth effects switch off. */
    void setFlat(boolean flat) {
        if (this.flat != flat) {
            this.flat = flat;
            lensBlur.setEnabled(!flat);
            rebuild();
        }
    }

    // Their shaders rebuild distance from a perspective depth buffer.
    private static boolean readsPerspectiveDepth(EffectLayer layer) {
        return layer.getEffect() == Effect.AMBIENT_OCCLUSION || layer.getEffect() == Effect.HAZE;
    }

    private void rebuild() {
        processor.removeAllFilters();
        for (AbstractShadowFilter<?> shadow : shadows) {
            processor.addFilter(shadow);
        }
        // The lens blurs before the sensor records, so before every effect and the grade.
        processor.addFilter(lensBlur);
        boolean gradeAdded = false;
        boolean smoothingAdded = false;
        for (EffectLayer layer : layers) {
            if (flat && readsPerspectiveDepth(layer)) {
                continue;
            }
            if (!layer.isVisible()) {
                continue;
            }
            if (!gradeAdded && (layer.isColourLook() || layer.isFinishing())) {
                processor.addFilter(grade);
                gradeAdded = true;
            }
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

    private Filter createEngineFilter(Effect effect) {
        return switch (effect) {
            case AMBIENT_OCCLUSION -> new SSAOFilter(0.6f, 2f, 0.25f, 0.1f);
            case HAZE -> new FogFilter(new ColorRGBA(0.85f, 0.87f, 0.9f, 1f), 1f, 30f);
            case BLOOM -> new BloomFilter(BloomFilter.GlowMode.Scene);
            case LENS_FLARE -> new LensFlareFilter(flareLights);
            case OUTLINE -> new CartoonEdgeFilter();
            case CROSS_HATCH -> new CrossHatchFilter();
            case POSTERIZE -> new PosterizationFilter(8);
            case ZOOM_BLUR -> new RadialBlurFilter(1f, 1f);
            default -> throw new IllegalStateException("No engine filter for " + effect);
        };
    }

    // Each setting's default gives the look the effect had before it had settings.
    private void applySettings(EffectLayer layer) {
        float s = layer.getStrength();
        Filter filter = layer.filter;
        if (filter instanceof ShaderEffectFilter shaderEffect) {
            shaderEffect.setStrength(s);
            if (layer.isColourFilter()) {
                applyColour(layer.getFilterColour(), shaderEffect);
            } else if (!layer.isLut()) {
                shaderEffect.setParam(shaderParam(layer));
            }
            return;
        }
        switch (layer.getEffect()) {
            case AMBIENT_OCCLUSION -> {
                SSAOFilter ssao = (SSAOFilter) filter;
                ssao.setIntensity(0.5f + s * 4f);
                ssao.setSampleRadius(layer.getSetting(0));
            }
            case HAZE -> {
                FogFilter fog = (FogFilter) filter;
                fog.setFogDensity(0.2f + s * 2.5f);
                fog.setFogDistance(layer.getSetting(0));
            }
            case BLOOM -> {
                BloomFilter bloom = (BloomFilter) filter;
                bloom.setBloomIntensity(0.5f + s * 3f);
                bloom.setExposureCutOff(0.6f - s * 0.4f);
                bloom.setBlurScale(layer.getSetting(0));
            }
            case OUTLINE -> {
                CartoonEdgeFilter outline = (CartoonEdgeFilter) filter;
                outline.setEdgeWidth(0.5f + s * 2.5f);
                outline.setEdgeIntensity(layer.getSetting(0) / 100f);
            }
            case CROSS_HATCH -> {
                CrossHatchFilter hatch = (CrossHatchFilter) filter;
                hatch.setLineDistance(10f - s * 6f);
                hatch.setLineThickness(layer.getSetting(0));
            }
            case POSTERIZE -> {
                PosterizationFilter posterize = (PosterizationFilter) filter;
                posterize.setNumColors(Math.round(16 - s * 13));
                posterize.setGamma(layer.getSetting(0));
            }
            case ZOOM_BLUR -> {
                RadialBlurFilter zoom = (RadialBlurFilter) filter;
                zoom.setSampleStrength(0.3f + s * 2.2f);
                zoom.setSampleDistance(layer.getSetting(0));
            }
            case LENS_FLARE -> {
                LensFlareFilter flare = (LensFlareFilter) filter;
                flare.setStrength(s);
                flare.setGhosts(layer.getSetting(0) / 100f);
                flare.setStreak(layer.getSetting(1) / 100f);
            }
            default -> {
            }
        }
    }

    private static float shaderParam(EffectLayer layer) {
        if (layer.getSettingCount() == 0) {
            return 0f;
        }
        float value = layer.getSetting(0);
        return switch (layer.getEffect()) {
            // 1 evenly, up to 3 only near the corners.
            case CHROMATIC -> 1f + 2f * value / 100f;
            case VIGNETTE, SEPIA, BLACK_AND_WHITE -> value / 100f;
            case HALFTONE -> value * FastMath.DEG_TO_RAD;
            default -> value;
        };
    }

    // Dividing by brightness keeps the light a real filter would let through, so only the tint changes.
    private static void applyColour(ColorRGBA colour, ShaderEffectFilter filter) {
        float level = Math.max(0.01f, 0.2126f * colour.r + 0.7152f * colour.g + 0.0722f * colour.b);
        filter.setColorScale(colour.r / level, colour.g / level, colour.b / level);
    }

    // Exposure is 2^stops; white balance is rescaled to the same brightness so it only changes the tint.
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
