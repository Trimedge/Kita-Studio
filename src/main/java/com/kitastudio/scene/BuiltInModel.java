package com.kitastudio.scene;

/**
 * The starter set of models on the shelf. All come from Poly Haven (polyhaven.com) under CC0,
 * so they can be shipped and used freely. The 1k-texture versions keep the studio light enough
 * for laptops with built-in graphics.
 */
public enum BuiltInModel {
    // Stands in for the mannequin head: a plain sculpted face for portrait lighting practice.
    MARBLE_BUST("Bust", "Models/marble_bust_01/marble_bust_01.gltf"),
    CAMERA("Camera", "Models/Camera_01/Camera_01.gltf"),
    VASE("Vase", "Models/ceramic_vase_01/ceramic_vase_01.gltf"),
    APPLE("Apple", "Models/food_apple_01/food_apple_01.gltf");

    private final String displayName;
    private final String assetPath;

    BuiltInModel(String displayName, String assetPath) {
        this.displayName = displayName;
        this.assetPath = assetPath;
    }

    public String getDisplayName() {
        return displayName;
    }

    String getAssetPath() {
        return assetPath;
    }
}
