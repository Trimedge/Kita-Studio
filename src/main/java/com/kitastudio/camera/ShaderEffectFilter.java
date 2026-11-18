package com.kitastudio.camera;

import com.jme3.asset.AssetManager;
import com.jme3.material.Material;
import com.jme3.math.Vector2f;
import com.jme3.math.Vector3f;
import com.jme3.math.Vector4f;
import com.jme3.post.Filter;
import com.jme3.renderer.RenderManager;
import com.jme3.renderer.ViewPort;

/**
 * One of our own picture effects (see MatDefs/Effects/Effect.frag). The mode number picks the effect;
 * the strength (0 to 1) says how much of it to apply.
 */
class ShaderEffectFilter extends Filter {

    private final int mode;
    private float strength = 0.5f;
    // The mode's one extra number, from the effect's first setting (see PostProcessing.shaderParam).
    private float param;
    private final Vector3f colorScale = new Vector3f(1, 1, 1);
    // Colour grade only: contrast, highlights, shadows, whites (x, y, z, w) and blacks, each from -1 to 1.
    private final Vector4f tone = new Vector4f();
    private float blacks;
    private Material material;

    ShaderEffectFilter(String name, int mode) {
        super(name);
        this.mode = mode;
    }

    void setStrength(float strength) {
        this.strength = strength;
        if (material != null) {
            material.setFloat("Strength", strength);
        }
    }

    void setParam(float param) {
        this.param = param;
        if (material != null) {
            material.setFloat("Param", param);
        }
    }

    /** Only used by the colour grade (mode 0): one multiplier per colour channel. */
    void setColorScale(float red, float green, float blue) {
        colorScale.set(red, green, blue);
        if (material != null) {
            material.setVector3("ColorScale", colorScale);
        }
    }

    /** Only used by the colour grade (mode 0): the tone sliders, each from -1 to 1. */
    void setTone(float contrast, float highlights, float shadows, float whites, float blacks) {
        tone.set(contrast, highlights, shadows, whites);
        this.blacks = blacks;
        if (material != null) {
            material.setVector4("Tone", tone);
            material.setFloat("Blacks", blacks);
        }
    }

    // Called by the engine when the filter is added and whenever the picture changes size.
    @Override
    protected void initFilter(AssetManager assetManager, RenderManager renderManager, ViewPort viewPort,
                              int width, int height) {
        material = new Material(assetManager, "MatDefs/Effects/Effect.j3md");
        material.setInt("Mode", mode);
        material.setFloat("Strength", strength);
        material.setVector3("ColorScale", colorScale);
        material.setFloat("Param", param);
        material.setVector4("Tone", tone);
        material.setFloat("Blacks", blacks);
        material.setVector2("Resolution", new Vector2f(width, height));
    }

    @Override
    protected Material getMaterial() {
        return material;
    }
}
