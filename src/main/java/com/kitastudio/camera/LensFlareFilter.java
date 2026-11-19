package com.kitastudio.camera;

import com.jme3.asset.AssetManager;
import com.jme3.material.Material;
import com.jme3.math.ColorRGBA;
import com.jme3.math.Vector3f;
import com.jme3.math.Vector4f;
import com.jme3.post.Filter;
import com.jme3.renderer.Camera;
import com.jme3.renderer.RenderManager;
import com.jme3.renderer.ViewPort;
import com.jme3.shader.VarType;
import com.kitastudio.lights.Lights;

/** Lens flare from studio lights shining into the lens (see MatDefs/Effects/LensFlare.frag). */
class LensFlareFilter extends Filter {

    // Must match the shader's array size.
    private static final int MAX_SOURCES = 8;
    // In picture heights.
    private static final float OUTSIDE_REACH = 0.6f;

    private final Lights lights;
    private float strength = 0.5f;
    private float ghosts = 1f;
    private float streak = 1f;
    private Material material;
    private Camera camera;
    private final Vector3f[] positions = new Vector3f[MAX_SOURCES];
    private final ColorRGBA[] colours = new ColorRGBA[MAX_SOURCES];
    private final Vector4f[] sources = new Vector4f[MAX_SOURCES];
    private final Vector4f[] tints = new Vector4f[MAX_SOURCES];
    private final Vector3f screen = new Vector3f();
    private final Vector3f ahead = new Vector3f();

    LensFlareFilter(Lights lights) {
        super("Lens flare");
        this.lights = lights;
        for (int i = 0; i < MAX_SOURCES; i++) {
            positions[i] = new Vector3f();
            colours[i] = new ColorRGBA();
            sources[i] = new Vector4f();
            tints[i] = new Vector4f();
        }
    }

    void setStrength(float strength) {
        this.strength = strength;
        if (material != null) {
            material.setFloat("Strength", strength);
        }
    }

    void setGhosts(float ghosts) {
        this.ghosts = ghosts;
        if (material != null) {
            material.setFloat("Ghosts", ghosts);
        }
    }

    void setStreak(float streak) {
        this.streak = streak;
        if (material != null) {
            material.setFloat("Streak", streak);
        }
    }

    @Override
    protected void initFilter(AssetManager assetManager, RenderManager renderManager, ViewPort viewPort,
                              int width, int height) {
        camera = viewPort.getCamera();
        material = new Material(assetManager, "MatDefs/Effects/LensFlare.j3md");
        material.setFloat("Ghosts", ghosts);
        material.setFloat("Streak", streak);
        material.setFloat("Strength", strength);
        material.setFloat("Aspect", (float) width / height);
        preFrame(0f);
    }

    @Override
    protected void preFrame(float tpf) {
        if (material == null) {
            return;
        }
        int found = lights == null ? 0 : lights.flareSources(camera.getLocation(), positions, colours);
        float viewWidth = camera.getViewPortRight() - camera.getViewPortLeft();
        float viewHeight = camera.getViewPortTop() - camera.getViewPortBottom();
        float aspect = viewWidth * camera.getWidth() / (viewHeight * camera.getHeight());
        int count = 0;
        for (int i = 0; i < found; i++) {
            if (positions[i].subtract(camera.getLocation(), ahead).dot(camera.getDirection()) <= 0f) {
                continue;
            }
            camera.getScreenCoordinates(positions[i], screen);
            float x = (screen.x / camera.getWidth() - camera.getViewPortLeft()) / viewWidth;
            float y = (screen.y / camera.getHeight() - camera.getViewPortBottom()) / viewHeight;
            // In picture heights.
            float outX = Math.max(0f, Math.max(-x, x - 1f)) * aspect;
            float outY = Math.max(0f, Math.max(-y, y - 1f));
            float show = 1f - (float) Math.sqrt(outX * outX + outY * outY) / OUTSIDE_REACH;
            if (show <= 0f) {
                continue;
            }
            sources[count].set(x, y, show, 0f);
            tints[count].set(colours[i].r, colours[i].g, colours[i].b, 0f);
            count++;
        }
        for (int i = count; i < MAX_SOURCES; i++) {
            sources[i].set(0f, 0f, 0f, 0f);
            tints[i].set(0f, 0f, 0f, 0f);
        }
        material.setInt("Count", count);
        material.setParam("Sources", VarType.Vector4Array, sources);
        material.setParam("Tints", VarType.Vector4Array, tints);
    }

    @Override
    protected Material getMaterial() {
        return material;
    }
}
