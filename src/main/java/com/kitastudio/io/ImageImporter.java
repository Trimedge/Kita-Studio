package com.kitastudio.io;

import com.jme3.texture.Image;
import com.jme3.texture.plugins.AWTLoader;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import javax.imageio.ImageIO;

/**
 * Reads a JPG or PNG from anywhere on disk into an engine image.
 */
public final class ImageImporter {

    private ImageImporter() {
    }

    /**
     * Safe to call from any thread: it only reads the file and builds the image data.
     * Showing the result must still happen on the engine thread.
     */
    public static Image load(File file) throws IOException {
        BufferedImage picture = ImageIO.read(file);
        if (picture == null) {
            throw new IOException("Not a JPG or PNG image: " + file.getName());
        }
        // Image files store rows top to bottom, the engine bottom to top, so flip it.
        return new AWTLoader().load(picture, true);
    }
}
