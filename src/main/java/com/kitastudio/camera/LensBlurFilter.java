package com.kitastudio.camera;

import com.jme3.asset.AssetManager;
import com.jme3.material.Material;
import com.jme3.math.Vector2f;
import com.jme3.post.Filter;
import com.jme3.renderer.Camera;
import com.jme3.renderer.RenderManager;
import com.jme3.renderer.ViewPort;

/**
 * Depth of field: what is nearer or farther than the focus distance is blurred as much as a real lens with this
 * focal length and aperture would blur it (see MatDefs/Effects/LensBlur.frag and the wiki's Photography units).
 */
class LensBlurFilter extends Filter {

    // Blur never grows past this share of the picture's height: wider would need more samples than is cheap,
    // and the same share keeps previews and exports of any size looking alike.
    private static final float MAX_RADIUS_SHARE = 0.025f;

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

    /** The lens in photography units: millimetres, f-number and metres. */
    void setLens(float focalLength, float aperture, float focusDistance) {
        this.focalLength = focalLength;
        this.aperture = aperture;
        this.focusDistance = focusDistance;
    }

    /** How many points each blurred pixel averages; more is smoother and slower (set from the quality). */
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

    // Called by the engine when the filter is added and whenever the picture changes size.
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

    // Every frame, because the lens can change and an export frame narrows the camera's view.
    @Override
    protected void preFrame(float tpf) {
        if (material == null) {
            return;
        }
        // How many picture pixels one millimetre of sensor covers. The projection's m11 is 1 / tan(half the
        // viewing angle), and tan(half the angle) is half the sensor height over the focal length; during an
        // export frame the angle is narrowed to the crop, so this also gives the export's pixels.
        float pixelsPerMm = 0.5f * pictureHeight * camera.getProjectionMatrix().m11 / focalLength;
        // A thin lens blurs a point at distance z into a circle f^2 / (N (s - f)) * |z - s| / z across
        // (all in millimetres); the shader multiplies this radius per unit by |z - s| / z.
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
