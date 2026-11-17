package com.kitastudio.scene;

import com.jme3.asset.AssetManager;
import com.jme3.material.Material;
import com.jme3.math.ColorRGBA;
import com.jme3.scene.Geometry;
import com.jme3.scene.Mesh;
import com.jme3.scene.VertexBuffer;
import com.jme3.texture.Texture2D;

/**
 * Flat picture panels for text props and cutouts: a rectangle with a picture on it, where the
 * see-through parts of the picture are cut away (and cast no shadow), like a cardboard cutout.
 */
final class FlatFaces {

    // Pixels more see-through than this are cut away.
    private static final float CUT_AWAY = 0.5f;

    private FlatFaces() {
    }

    /**
     * A rectangle from ({@code left}, {@code bottom}) to ({@code right}, {@code top}) at depth {@code z},
     * facing towards the camera (+z) or away from it. The picture's corners land on the rectangle's corners,
     * so seen from behind it is mirrored, as the back of a real cutout would be.
     */
    static Geometry face(String name, float left, float bottom, float right, float top, float z, boolean front) {
        float normal = front ? 1f : -1f;
        Mesh mesh = new Mesh();
        mesh.setBuffer(VertexBuffer.Type.Position, 3, new float[] {
            left, bottom, z, right, bottom, z, right, top, z, left, top, z});
        mesh.setBuffer(VertexBuffer.Type.Normal, 3, new float[] {
            0, 0, normal, 0, 0, normal, 0, 0, normal, 0, 0, normal});
        mesh.setBuffer(VertexBuffer.Type.TexCoord, 2, new float[] {0, 0, 1, 0, 1, 1, 0, 1});
        // Triangles count as facing whichever side their corners go round anticlockwise.
        mesh.setBuffer(VertexBuffer.Type.Index, 3, front ? new short[] {0, 1, 2, 0, 2, 3}
                : new short[] {0, 2, 1, 0, 3, 2});
        mesh.updateBound();
        return new Geometry(name, mesh);
    }

    /** A lit material showing {@code picture}, tinted by {@code colour}, with see-through parts cut away. */
    static Material pictureMaterial(AssetManager assetManager, Texture2D picture, ColorRGBA colour) {
        Material material = plainMaterial(assetManager, colour);
        material.setTexture("DiffuseMap", picture);
        // The cut is also used when drawing shadows, so the shadow has the picture's shape.
        material.setFloat("AlphaDiscardThreshold", CUT_AWAY);
        return material;
    }

    /** A lit material in one colour, like the floor's. */
    static Material plainMaterial(AssetManager assetManager, ColorRGBA colour) {
        Material material = new Material(assetManager, "Common/MatDefs/Light/Lighting.j3md");
        material.setBoolean("UseMaterialColors", true);
        material.setColor("Diffuse", colour);
        return material;
    }
}
