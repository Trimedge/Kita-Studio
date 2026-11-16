package com.kitastudio.ui;

import com.jme3.math.ColorRGBA;
import com.jme3.texture.Texture;
import com.jme3.texture.Texture2D;
import com.jme3.texture.plugins.AWTLoader;
import com.simsilica.lemur.component.TbtQuadBackgroundComponent;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.geom.RoundRectangle2D;
import java.awt.image.BufferedImage;

/**
 * Rounded-corner backgrounds for Lemur, which itself only draws square ones.
 *
 * Each shape is a small white picture of a rounded rectangle. Lemur's "three by three" (TBT)
 * background cuts it into nine pieces: the four corners keep their size, the edges and middle stretch.
 * So one tiny picture fits a button of any size, and tinting it gives any colour.
 */
final class RoundedShapes {

    private RoundedShapes() {
    }

    /** A filled rounded rectangle. {@code padX} and {@code padY} are the space between the edge and the content. */
    static TbtQuadBackgroundComponent filled(ColorRGBA color, int radius, float padX, float padY) {
        return create(draw(radius, false), radius, color, padX, padY);
    }

    /** Only the 1-pixel outline of a rounded rectangle, for outlined buttons. */
    static TbtQuadBackgroundComponent outlined(ColorRGBA color, int radius, float padX, float padY) {
        return create(draw(radius, true), radius, color, padX, padY);
    }

    private static TbtQuadBackgroundComponent create(Texture2D texture, int radius, ColorRGBA color,
                                                     float padX, float padY) {
        int size = texture.getImage().getWidth();
        // Cut lines just inside the corners: everything between them stretches.
        TbtQuadBackgroundComponent background = TbtQuadBackgroundComponent.create(
                texture, 1f, radius, radius, size - radius, size - radius, 0.01f, false);
        background.setColor(color);
        background.setMargin(padX, padY);
        return background;
    }

    private static Texture2D draw(int radius, boolean outlineOnly) {
        // Corners on both sides plus a few stretchable pixels in the middle.
        int size = radius * 2 + 4;
        BufferedImage picture = new BufferedImage(size, size, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = picture.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
        g.setColor(Color.WHITE);
        if (outlineOnly) {
            g.setStroke(new BasicStroke(1.5f));
            g.draw(new RoundRectangle2D.Float(0.75f, 0.75f, size - 1.5f, size - 1.5f, radius * 2f, radius * 2f));
        } else {
            g.fill(new RoundRectangle2D.Float(0, 0, size, size, radius * 2f, radius * 2f));
        }
        g.dispose();

        Texture2D texture = new Texture2D(new AWTLoader().load(picture, true));
        texture.setMinFilter(Texture.MinFilter.BilinearNoMipMaps);
        texture.setMagFilter(Texture.MagFilter.Bilinear);
        return texture;
    }
}
