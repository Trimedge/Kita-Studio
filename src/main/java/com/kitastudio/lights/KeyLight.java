package com.kitastudio.lights;

import com.jme3.asset.AssetManager;
import com.jme3.light.SpotLight;
import com.jme3.math.ColorRGBA;
import com.jme3.math.FastMath;
import com.jme3.math.Vector3f;
import com.jme3.renderer.ViewPort;
import com.jme3.scene.Node;
import com.jme3.shadow.SpotLightShadowRenderer;

/**
 * The main light of the shot. It always points at the subject, like a light on a stand
 * that the photographer re-aims every time they move it.
 */
public class KeyLight {

    // Shadow map size in pixels: bigger is sharper but slower.
    // Kept in one place so the Low / Medium / High quality setting can change it later.
    private static final int SHADOW_MAP_SIZE = 2048;
    // Keeps the light from going through the floor.
    private static final float MIN_HEIGHT = 0.2f;

    private final SpotLight spot = new SpotLight();
    private final Vector3f target;
    private final Vector3f position;
    // Reused every time the light moves, so moving creates no new objects each frame.
    private final Vector3f direction = new Vector3f();

    public KeyLight(AssetManager assetManager, Node scene, ViewPort viewPort,
                    Vector3f startPosition, Vector3f target) {
        this.position = startPosition.clone();
        this.target = target.clone();

        spot.setColor(ColorRGBA.White.mult(2f));
        // How far the light reaches, and how wide its cone is (soft edge between inner and outer).
        spot.setSpotRange(30f);
        spot.setSpotInnerAngle(20f * FastMath.DEG_TO_RAD);
        spot.setSpotOuterAngle(35f * FastMath.DEG_TO_RAD);
        scene.addLight(spot);

        // Lights alone do not make shadows; this renderer draws them after the scene each frame.
        SpotLightShadowRenderer shadows = new SpotLightShadowRenderer(assetManager, SHADOW_MAP_SIZE);
        shadows.setLight(spot);
        viewPort.addProcessor(shadows);

        applyPosition();
    }

    /** Moves the light by the given amount in world units, then re-aims it at the subject. */
    public void move(float dx, float dy, float dz) {
        position.addLocal(dx, dy, dz);
        if (position.y < MIN_HEIGHT) {
            position.y = MIN_HEIGHT;
        }
        applyPosition();
    }

    private void applyPosition() {
        spot.setPosition(position);
        // Direction = from the light towards the subject, length 1.
        target.subtract(position, direction).normalizeLocal();
        spot.setDirection(direction);
    }
}
