package com.kitastudio.camera;

import com.jme3.asset.AssetManager;
import com.jme3.material.Material;
import com.jme3.math.Vector2f;
import com.jme3.math.Vector3f;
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
    private final Vector3f colorScale = new Vector3f(1, 1, 1);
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

    /** Only used by the colour grade (mode 0): one multiplier per colour channel. */
    void setColorScale(float red, float green, float blue) {
        colorScale.set(red, green, blue);
        if (material != null) {
            material.setVector3("ColorScale", colorScale);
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
        material.setVector2("Resolution", new Vector2f(width, height));
    }

    @Override
    protected Material getMaterial() {
        return material;
    }
}
