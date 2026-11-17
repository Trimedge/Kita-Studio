package com.kitastudio.scene;

/** The starter models on the shelf: Poly Haven, CC0, 1k textures to stay light on built-in graphics. */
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
