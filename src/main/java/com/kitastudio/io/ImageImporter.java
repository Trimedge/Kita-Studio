package com.kitastudio.io;

import com.jme3.texture.Image;
import com.jme3.texture.plugins.AWTLoader;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import java.util.Iterator;
import javax.imageio.ImageIO;
import javax.imageio.ImageReader;
import javax.imageio.stream.ImageInputStream;

/** Reads a JPG or PNG from anywhere on disk into an engine image. */
public final class ImageImporter {

    // The largest picture read, in pixels (about 8000 x 8000). A tiny file can claim to be far bigger, and
    // decoding it would take all the memory; pictures from shared scene files are checked first.
    private static final long MAX_PIXELS = 64L * 1000 * 1000;

    private ImageImporter() {
    }

    /**
     * Safe to call from any thread: it only reads the file and builds the image data.
     * Showing the result must still happen on the engine thread.
     */
    public static Image load(File file) throws IOException {
        BufferedImage picture = read(file);
        if (picture == null) {
            throw new IOException("Not a JPG or PNG image: " + file.getName());
        }
        // Image files store rows top to bottom, the engine bottom to top, so flip it.
        return new AWTLoader().load(picture, true);
    }

    /**
     * Reads a picture from a file or stream, or returns null if it is not a picture; refuses one with more than
     * {@link #MAX_PIXELS} pixels before decoding it.
     */
    static BufferedImage read(Object source) throws IOException {
        try (ImageInputStream in = ImageIO.createImageInputStream(source)) {
            if (in == null) {
                return null;
            }
            Iterator<ImageReader> readers = ImageIO.getImageReaders(in);
            if (!readers.hasNext()) {
                return null;
            }
            ImageReader reader = readers.next();
            try {
                reader.setInput(in, true, true);
                if ((long) reader.getWidth(0) * reader.getHeight(0) > MAX_PIXELS) {
                    throw new IOException("The picture is too large to open");
                }
                return reader.read(0);
            } finally {
                reader.dispose();
            }
        }
    }
}
