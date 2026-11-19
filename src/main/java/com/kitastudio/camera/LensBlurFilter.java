package com.kitastudio.camera;

import com.jme3.asset.AssetManager;
import com.jme3.material.Material;
import com.jme3.math.Vector2f;
import com.jme3.post.Filter;
import com.jme3.renderer.Camera;
import com.jme3.renderer.RenderManager;
import com.jme3.renderer.ViewPort;

/** Depth of field blurred as a real lens would (see MatDefs/Effects/LensBlur.frag). */
class LensBlurFilter extends Filter {

    // Capped as a share of height, so previews match exports of any size. 8 % covers an 85 mm f/1.4
    // portrait's background; only long, wide-open lenses close up would blur more.
    private static final float MAX_RADIUS_SHARE = 0.08f;

    private float focalLength = StudioCamera.DEFAULT_FOCAL_LENGTH;
    private float aperture = StudioCamera.DEFAULT_APERTURE;
    private float focusDistance = StudioCamera.DEFAULT_FOCUS_DISTANCE;
    private int samples = 24;
    private Material material;
    private Camera camera;
    private int pictureHeight;

    LensBlurFilter() {
        super("Lens blur");
    }

    /** Millimetres, f-number and metres. */
    void setLens(float focalLength, float aperture, float focusDistance) {
        this.focalLength = focalLength;
        this.aperture = aperture;
        this.focusDistance = focusDistance;
    }

    void setSamples(int samples) {
        this.samples = samples;
        if (material != null) {
            material.setInt("Samples", samples);
        }
    }

    @Override
    protected boolean isRequiresDepthTexture() {
        return true;
    }

    @Override
    protected void initFilter(AssetManager assetManager, RenderManager renderManager, ViewPort viewPort,
                              int width, int height) {
        camera = viewPort.getCamera();
        pictureHeight = height;
        material = new Material(assetManager, "MatDefs/Effects/LensBlur.j3md");
        material.setInt("Samples", samples);
        material.setVector2("PixelSize", new Vector2f(1f / width, 1f / height));
        material.setFloat("MaxRadius", MAX_RADIUS_SHARE * height);
        preFrame(0f);
    }

    // Every frame: an export frame narrows the camera's view.
    @Override
    protected void preFrame(float tpf) {
        if (material == null) {
            return;
        }
        // Picture pixels per sensor mm: m11 = 1 / tan(half angle) = focal length / half sensor height.
        float pixelsPerMm = 0.5f * pictureHeight * camera.getProjectionMatrix().m11 / focalLength;
        // Thin lens: circle = f^2 / (N (s - f)) * |z - s| / z mm; the shader applies |z - s| / z.
        float focusMm = Math.max(focusDistance * 1000f, focalLength + 1f);
        float circleMm = focalLength * focalLength / (aperture * (focusMm - focalLength));
        material.setFloat("FocusDistance", focusDistance);
        material.setFloat("RadiusScale", 0.5f * circleMm * pixelsPerMm);
    }

    @Override
    protected Material getMaterial() {
        return material;
    }
}
