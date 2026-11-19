package com.kitastudio.camera;

import com.jme3.asset.AssetManager;
import com.jme3.material.Material;
import com.jme3.math.Vector2f;
import com.jme3.math.Vector3f;
import com.jme3.math.Vector4f;
import com.jme3.post.Filter;
import com.jme3.renderer.RenderManager;
import com.jme3.renderer.ViewPort;

/** One of our own picture effects (see MatDefs/Effects/Effect.frag), picked by mode number. */
class ShaderEffectFilter extends Filter {

    private final int mode;
    private float strength = 0.5f;
    // From the effect's first setting (see PostProcessing.shaderParam).
    private float param;
    private final Vector3f colorScale = new Vector3f(1, 1, 1);
    // Colour grade only: contrast, highlights, shadows, whites (x, y, z, w), each -1 to 1.
    private final Vector4f tone = new Vector4f();
    private float blacks;
    // LUT mode (11) only.
    private LookUpTable lut;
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

    /** Colour grade (mode 0) only. */
    void setColorScale(float red, float green, float blue) {
        colorScale.set(red, green, blue);
        if (material != null) {
            material.setVector3("ColorScale", colorScale);
        }
    }

    /** Colour grade (mode 0) only; each -1 to 1. */
    void setTone(float contrast, float highlights, float shadows, float whites, float blacks) {
        tone.set(contrast, highlights, shadows, whites);
        this.blacks = blacks;
        if (material != null) {
            material.setVector4("Tone", tone);
            material.setFloat("Blacks", blacks);
        }
    }

    /** LUT mode only; set before the filter starts. */
    void setLut(LookUpTable lut) {
        this.lut = lut;
    }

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
        if (lut != null) {
            material.setTexture("Lut", lut.getTexture());
            material.setFloat("LutSize", lut.getSize());
            material.setVector3("LutMin", lut.getDomainMin());
            material.setVector3("LutMax", lut.getDomainMax());
        }
        material.setVector2("Resolution", new Vector2f(width, height));
    }

    @Override
    protected Material getMaterial() {
        return material;
    }
}
