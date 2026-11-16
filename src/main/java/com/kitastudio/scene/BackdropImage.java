package com.kitastudio.scene;

import com.jme3.texture.Texture2D;
import java.io.File;

/**
 * One imported backdrop picture, kept so the user can switch back to it later.
 */
public class BackdropImage {

    private final String name;
    private final File file;
    // The engine texture stays inside the scene package.
    final Texture2D texture;

    BackdropImage(String name, File file, Texture2D texture) {
        this.name = name;
        this.file = file;
        this.texture = texture;
    }

    public String getName() {
        return name;
    }

    /** The picture's file on disk, so a saved scene can load it again. */
    public File getFile() {
        return file;
    }
}
