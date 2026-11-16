package com.kitastudio.scene;

import com.jme3.texture.Texture2D;

/**
 * One imported backdrop picture, kept so the user can switch back to it later.
 */
public class BackdropImage {

    private final String name;
    // The engine texture stays inside the scene package.
    final Texture2D texture;

    BackdropImage(String name, Texture2D texture) {
        this.name = name;
        this.texture = texture;
    }

    public String getName() {
        return name;
    }
}
