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

    // A tiny file can claim huge dimensions; refuse before decoding to protect memory.
    private static final long MAX_PIXELS = 64L * 1000 * 1000;

    private ImageImporter() {
    }

    /** Any thread; showing the result must happen on the engine thread. */
    public static Image load(File file) throws IOException {
        BufferedImage picture = read(file);
        if (picture == null) {
            throw new IOException("Not a JPG or PNG image: " + file.getName());
        }
        // Files store rows top to bottom, the engine bottom to top.
        return new AWTLoader().load(picture, true);
    }

    /** Null if not a picture; refuses more than {@link #MAX_PIXELS} pixels before decoding. */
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
