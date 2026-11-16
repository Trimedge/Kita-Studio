package com.kitastudio.ui;

import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import javax.imageio.ImageIO;

/**
 * The Kita Studio logo (three shutter blades), from src/main/resources/Branding/logo.png,
 * at whatever size a window title, launcher or top bar needs.
 */
public final class Logo {

    private static BufferedImage original;

    private Logo() {
    }

    /** The logo scaled smoothly to {@code size} x {@code size} pixels. */
    public static BufferedImage at(int size) {
        BufferedImage scaled = new BufferedImage(size, size, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = scaled.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
        g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
        g.drawImage(original(), 0, 0, size, size, null);
        g.dispose();
        return scaled;
    }

    /** The sizes operating systems pick from for window and taskbar icons. */
    public static BufferedImage[] windowIcons() {
        return new BufferedImage[] {at(16), at(32), at(64), at(128), at(256)};
    }

    private static synchronized BufferedImage original() {
        if (original == null) {
            try (InputStream in = Logo.class.getResourceAsStream("/Branding/logo.png")) {
                if (in == null) {
                    throw new IOException("Branding/logo.png is missing");
                }
                original = ImageIO.read(in);
            } catch (IOException e) {
                throw new UncheckedIOException(e);
            }
        }
        return original;
    }
}
