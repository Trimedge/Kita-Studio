package com.kitastudio.ui;

import com.jme3.asset.AssetManager;
import com.jme3.font.BitmapCharacter;
import com.jme3.font.BitmapCharacterSet;
import com.jme3.font.BitmapFont;
import com.jme3.material.Material;
import com.jme3.material.RenderState.BlendMode;
import com.jme3.texture.Texture;
import com.jme3.texture.Texture2D;
import com.jme3.texture.plugins.AWTLoader;
import java.awt.Color;
import java.awt.Font;
import java.awt.FontFormatException;
import java.awt.FontMetrics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;

/**
 * Turns a TrueType font file into an engine font. The engine can only draw "bitmap fonts":
 * one picture holding every letter, plus a table saying where each letter sits in it.
 * Java can draw TrueType letters, so we draw them into a picture ourselves when the studio starts.
 * Each size gets its own picture, so text is sharp instead of being stretched from another size.
 */
final class FontFactory {

    // Every letter, digit and sign on a keyboard, plus a few extras the panel uses.
    private static final String EXTRA_CHARACTERS = "\u00B0\u2026\u2212\u00B7\u2192\u00AB\u00BB\u00D7";
    private static final int ATLAS_WIDTH = 512;
    // Empty pixels around each letter so neighbours never bleed into each other.
    private static final int PADDING = 2;

    private FontFactory() {
    }

    /**
     * @param resource a .ttf file on the classpath, for example "/Fonts/Inter-Regular.ttf"
     * @param size     the height of the letters in pixels
     */
    static BitmapFont create(AssetManager assetManager, String resource, int size) {
        Font font = loadTrueType(resource).deriveFont((float) size);
        String characters = allCharacters();

        // A scratch picture is needed to measure the letters before we know how big the atlas must be.
        Graphics2D scratch = new BufferedImage(1, 1, BufferedImage.TYPE_INT_ARGB).createGraphics();
        scratch.setFont(font);
        FontMetrics metrics = scratch.getFontMetrics();
        int ascent = metrics.getAscent();
        int cellHeight = ascent + metrics.getDescent();
        int atlasHeight = measureAtlasHeight(metrics, characters, cellHeight);
        scratch.dispose();

        BufferedImage atlas = new BufferedImage(ATLAS_WIDTH, atlasHeight, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = atlas.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_FRACTIONALMETRICS, RenderingHints.VALUE_FRACTIONALMETRICS_OFF);
        g.setFont(font);
        // White letters: the engine tints them to whatever text colour the style asks for.
        g.setColor(Color.WHITE);

        BitmapCharacterSet charSet = new BitmapCharacterSet();
        int x = PADDING;
        int y = PADDING;
        for (char c : characters.toCharArray()) {
            int advance = metrics.charWidth(c);
            // Room for letters that lean past their advance, like "f" or "j".
            int cellWidth = advance + 2 * PADDING;
            if (x + cellWidth > ATLAS_WIDTH) {
                x = PADDING;
                y += cellHeight + PADDING;
            }
            g.drawString(String.valueOf(c), x + PADDING, y + ascent);
            charSet.addCharacter(c, describe(c, x, y, cellWidth, cellHeight, advance));
            x += cellWidth + PADDING;
        }
        g.dispose();

        charSet.setRenderedSize(size);
        charSet.setLineHeight(metrics.getHeight());
        charSet.setBase(ascent);
        charSet.setWidth(ATLAS_WIDTH);
        charSet.setHeight(atlasHeight);

        BitmapFont bitmapFont = new BitmapFont();
        bitmapFont.setCharSet(charSet);
        bitmapFont.setPages(new Material[] {pageMaterial(assetManager, atlas)});
        return bitmapFont;
    }

    // Where one letter sits in the atlas and how far the pen moves after drawing it.
    private static BitmapCharacter describe(char c, int x, int y, int width, int height, int advance) {
        BitmapCharacter character = new BitmapCharacter(c);
        character.setX(x);
        character.setY(y);
        character.setWidth(width);
        character.setHeight(height);
        character.setXOffset(-PADDING);
        character.setYOffset(0);
        character.setXAdvance(advance);
        character.setPage(0);
        return character;
    }

    // Same material the engine's own font loader uses: the atlas as a see-through picture tinted by vertex colour.
    private static Material pageMaterial(AssetManager assetManager, BufferedImage atlas) {
        // Picture rows run top to bottom, the engine's bottom to top, so flip it like the font loader does.
        Texture2D texture = new Texture2D(new AWTLoader().load(atlas, true));
        texture.setMinFilter(Texture.MinFilter.BilinearNoMipMaps);
        texture.setMagFilter(Texture.MagFilter.Bilinear);
        Material material = new Material(assetManager, "Common/MatDefs/Misc/Unshaded.j3md");
        material.setTexture("ColorMap", texture);
        material.setBoolean("VertexColor", true);
        material.getAdditionalRenderState().setBlendMode(BlendMode.Alpha);
        return material;
    }

    private static int measureAtlasHeight(FontMetrics metrics, String characters, int cellHeight) {
        int x = PADDING;
        int height = PADDING + cellHeight + PADDING;
        for (char c : characters.toCharArray()) {
            int cellWidth = metrics.charWidth(c) + 2 * PADDING;
            if (x + cellWidth > ATLAS_WIDTH) {
                x = PADDING;
                height += cellHeight + PADDING;
            }
            x += cellWidth + PADDING;
        }
        return height;
    }

    private static String allCharacters() {
        StringBuilder characters = new StringBuilder();
        for (char c = 32; c < 127; c++) {
            characters.append(c);
        }
        return characters.append(EXTRA_CHARACTERS).toString();
    }

    /** Reads a .ttf file from the classpath at size 1; call deriveFont for the size you need. */
    static Font loadTrueType(String resource) {
        try (InputStream in = FontFactory.class.getResourceAsStream(resource)) {
            if (in == null) {
                throw new IOException("Font not found on the classpath: " + resource);
            }
            return Font.createFont(Font.TRUETYPE_FONT, in);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        } catch (FontFormatException e) {
            throw new IllegalStateException("Not a TrueType font: " + resource, e);
        }
    }
}
