package com.kitastudio.ui;

import com.jme3.math.ColorRGBA;
import com.jme3.math.Vector2f;
import com.jme3.texture.Texture;
import com.jme3.texture.Texture2D;
import com.jme3.texture.plugins.AWTLoader;
import com.simsilica.lemur.HAlignment;
import com.simsilica.lemur.component.IconComponent;
import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.font.GlyphVector;
import java.awt.geom.Rectangle2D;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.util.EnumMap;
import java.util.Map;
import java.util.Properties;

/**
 * Turns Lucide font letters into small pictures Lemur can show next to (or instead of) button text.
 * Each icon is drawn once, in white at twice its screen size so it stays sharp, then tinted per use.
 */
final class Icons {

    /** How big icons appear on screen, in pixels. */
    static final float SIZE = 16f;
    // Drawn at twice the screen size and shown at half scale, so edges stay crisp.
    private static final int DRAWN_SIZE = 40;
    private static final float SCALE = SIZE / DRAWN_SIZE;

    private static final Map<Icon, Texture2D> TEXTURES = new EnumMap<>(Icon.class);
    private static Font lucide;
    private static Properties codes;

    private Icons() {
    }

    /** An icon ready to put on a Lemur label or button with {@code setIcon}, tinted {@code colour}. */
    static IconComponent component(Icon icon, ColorRGBA colour) {
        IconComponent component = new IconComponent(texture(icon), new Vector2f(SCALE, SCALE), 0f, 0f, 0.01f, false);
        component.setColor(colour);
        component.setHAlignment(HAlignment.Left);
        // Space between the icon and any text after it.
        component.setMargin(4f, 0f);
        return component;
    }

    private static Texture2D texture(Icon icon) {
        return TEXTURES.computeIfAbsent(icon, Icons::draw);
    }

    private static Texture2D draw(Icon icon) {
        loadFont();
        String code = codes.getProperty(icon.getLucideName());
        if (code == null) {
            throw new IllegalStateException("No Lucide code for " + icon.getLucideName());
        }
        String letter = new String(Character.toChars(Integer.parseInt(code, 16)));

        BufferedImage picture = new BufferedImage(DRAWN_SIZE, DRAWN_SIZE, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = picture.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        Font font = lucide.deriveFont(DRAWN_SIZE * 0.9f);
        g.setFont(font);
        // Centre the drawn shape itself (not the letter's box), so every icon sits in the middle.
        GlyphVector glyph = font.createGlyphVector(g.getFontRenderContext(), letter);
        Rectangle2D bounds = glyph.getVisualBounds();
        float x = (float) ((DRAWN_SIZE - bounds.getWidth()) / 2 - bounds.getX());
        float y = (float) ((DRAWN_SIZE - bounds.getHeight()) / 2 - bounds.getY());
        g.setColor(Color.WHITE);
        g.drawGlyphVector(glyph, x, y);
        g.dispose();

        Texture2D texture = new Texture2D(new AWTLoader().load(picture, true));
        texture.setMinFilter(Texture.MinFilter.BilinearNoMipMaps);
        texture.setMagFilter(Texture.MagFilter.Bilinear);
        return texture;
    }

    private static void loadFont() {
        if (lucide != null) {
            return;
        }
        lucide = FontFactory.loadTrueType("/Icons/lucide.ttf");
        codes = new Properties();
        try (InputStream in = Icons.class.getResourceAsStream("/Icons/lucide-codepoints.properties")) {
            if (in == null) {
                throw new IOException("Icons/lucide-codepoints.properties is missing");
            }
            codes.load(in);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
