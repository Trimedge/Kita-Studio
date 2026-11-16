package com.kitastudio.scene;

import com.jme3.asset.AssetManager;
import com.jme3.texture.Texture2D;
import com.jme3.texture.plugins.AWTLoader;
import java.awt.Color;
import java.awt.GradientPaint;
import java.awt.Graphics2D;
import java.awt.RadialGradientPaint;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import javax.imageio.ImageIO;

/**
 * Ready-made backdrops for inspiration. Studio paper colours are painted by the program; the photos are
 * from Poly Haven (polyhaven.com) under CC0, cropped from their panoramas to a normal lens view.
 */
public enum PremadeBackdrop {
    WHITE_SWEEP("White sweep", Category.STUDIO, new Color(0xE9E9E9), new Color(0xFFFFFF)),
    GREY_PAPER("Grey paper", Category.STUDIO, new Color(0x6E7073), new Color(0xA7A9AC)),
    BLACK_VELVET("Black velvet", Category.STUDIO, new Color(0x050505), new Color(0x1C1C1E)),
    WARM_BEIGE("Warm beige", Category.STUDIO, new Color(0xC9B49A), new Color(0xEDE1D1)),
    DUSTY_BLUE("Dusty blue", Category.STUDIO, new Color(0x4F6476), new Color(0x93A8B9)),

    COSY_LOFT("Cosy loft", "brown_photostudio_02"),
    BRIGHT_HALLWAY("Bright hallway", "lebombo"),
    SEA_SUNSET("Sea sunset", "venice_sunset"),
    MISTY_BEACH("Misty beach", "fish_hoek_beach"),
    SUNLIT_FOREST("Sunlit forest", "forest_slope"),
    SNOWY_PARK("Snowy park", "snowy_forest_path_01"),
    CITY_STREET("City street", "potsdamer_platz"),
    NIGHT_SKYLINE("Night skyline", "shanghai_bund");

    /** Studio paper colours, or photos of places. */
    public enum Category { STUDIO, PLACE }

    // Painted backdrops are made at this size; the backdrop is stretched to cover the view anyway.
    private static final int PAINT_WIDTH = 1024;
    private static final int PAINT_HEIGHT = 576;

    private final String displayName;
    private final Category category;
    private final Color edge;
    private final Color centre;
    private final String photoId;

    // A studio paper: a soft glow from the centre outwards, like a lit backdrop roll.
    PremadeBackdrop(String displayName, Category category, Color edge, Color centre) {
        this.displayName = displayName;
        this.category = category;
        this.edge = edge;
        this.centre = centre;
        this.photoId = null;
    }

    // A photo from src/main/resources/Backdrops.
    PremadeBackdrop(String displayName, String photoId) {
        this.displayName = displayName;
        this.category = Category.PLACE;
        this.edge = null;
        this.centre = null;
        this.photoId = photoId;
    }

    public String getDisplayName() {
        return displayName;
    }

    public Category getCategory() {
        return category;
    }

    /**
     * A small picture of the backdrop for the library, {@code width} x {@code height} pixels.
     * Read with plain Java image tools, so showing the library never loads the full photos into the engine.
     */
    public BufferedImage preview(int width, int height) {
        BufferedImage full = photoId == null ? paint() : readPhoto();
        BufferedImage small = new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = small.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
        g.drawImage(full, 0, 0, width, height, null);
        g.dispose();
        return small;
    }

    Texture2D load(AssetManager assetManager) {
        if (photoId != null) {
            return (Texture2D) assetManager.loadTexture("Backdrops/" + photoId + ".jpg");
        }
        return new Texture2D(new AWTLoader().load(paint(), true));
    }

    private BufferedImage readPhoto() {
        try (InputStream in = PremadeBackdrop.class.getResourceAsStream("/Backdrops/" + photoId + ".jpg")) {
            if (in == null) {
                throw new IOException("Backdrops/" + photoId + ".jpg is missing");
            }
            return ImageIO.read(in);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private BufferedImage paint() {
        BufferedImage picture = new BufferedImage(PAINT_WIDTH, PAINT_HEIGHT, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = picture.createGraphics();
        // A gentle top-to-bottom shade first, then a soft light patch in the middle on top.
        g.setPaint(new GradientPaint(0, 0, edge, 0, PAINT_HEIGHT, centre));
        g.fillRect(0, 0, PAINT_WIDTH, PAINT_HEIGHT);
        Color glow = new Color(centre.getRed(), centre.getGreen(), centre.getBlue(), 200);
        Color clear = new Color(centre.getRed(), centre.getGreen(), centre.getBlue(), 0);
        g.setPaint(new RadialGradientPaint(PAINT_WIDTH / 2f, PAINT_HEIGHT * 0.45f, PAINT_WIDTH * 0.55f,
                new float[] {0f, 1f}, new Color[] {glow, clear}));
        g.fillRect(0, 0, PAINT_WIDTH, PAINT_HEIGHT);
        g.dispose();
        return picture;
    }
}
