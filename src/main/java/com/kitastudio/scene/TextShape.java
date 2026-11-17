package com.kitastudio.scene;

import com.jme3.asset.AssetManager;
import com.jme3.material.Material;
import com.jme3.material.RenderState.FaceCullMode;
import com.jme3.math.ColorRGBA;
import com.jme3.scene.Geometry;
import com.jme3.scene.Mesh;
import com.jme3.scene.Node;
import com.jme3.scene.VertexBuffer;
import com.jme3.texture.Texture;
import com.jme3.texture.Texture2D;
import com.jme3.texture.plugins.AWTLoader;
import java.awt.Color;
import java.awt.Font;
import java.awt.FontFormatException;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.Shape;
import java.awt.font.FontRenderContext;
import java.awt.geom.FlatteningPathIterator;
import java.awt.geom.PathIterator;
import java.awt.geom.Rectangle2D;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.util.ArrayList;
import java.util.List;

/**
 * 3D letters, like signage cut from thick board, in the Inter font.
 *
 * Java can give the outline of any text as a shape. The letters' sides are built straight from that
 * outline: every short piece of it becomes a wall, as deep as the letters are thick. The flat front and
 * back are panels with a picture of the text on them, cut away outside the letters (see {@link FlatFaces}).
 * That avoids having to fill the letter shapes with triangles, which is tricky for letters with holes
 * such as "o" and "B". Sizes here are in "em": one unit is the font size.
 */
final class TextShape {

    // The font size the outline is taken at; bigger means smoother curves.
    private static final float FONT_SIZE = 100f;
    // How thick the letters are, as a share of the font size.
    private static final float DEPTH = 0.2f;
    // Texture pixels per outline unit for the faces, and the widest texture allowed.
    private static final float PIXELS_PER_UNIT = 2f;
    private static final int MAX_TEXTURE = 4096;
    // How closely the curved outline is followed, in outline units.
    private static final double FLATNESS = 0.4;

    private static Font font;

    private TextShape() {
    }

    /** The letters of {@code text} as a node of three parts: front, back and sides. */
    static Node build(AssetManager assetManager, String text, ColorRGBA colour) {
        Shape outline = font().createGlyphVector(new FontRenderContext(null, true, true), text).getOutline();
        Rectangle2D bounds = outline.getBounds2D();
        Node letters = new Node("Text");
        if (bounds.isEmpty()) {
            return letters;
        }

        // The outline counts y downwards from the text's baseline; the 3D scene counts up. So y is flipped.
        float left = (float) bounds.getMinX() / FONT_SIZE;
        float right = (float) bounds.getMaxX() / FONT_SIZE;
        float top = (float) -bounds.getMinY() / FONT_SIZE;
        float bottom = (float) -bounds.getMaxY() / FONT_SIZE;
        float half = DEPTH / 2f;

        Material faceMaterial = FlatFaces.pictureMaterial(assetManager, picture(outline, bounds), colour);
        Geometry front = FlatFaces.face("Text front", left, bottom, right, top, half, true);
        Geometry back = FlatFaces.face("Text back", left, bottom, right, top, -half, false);
        front.setMaterial(faceMaterial);
        back.setMaterial(faceMaterial);

        Geometry sides = new Geometry("Text sides", sides(outline, half));
        Material sideMaterial = FlatFaces.plainMaterial(assetManager, colour);
        // Which way each wall's triangles go round depends on how the font drew the letter, so draw both sides.
        sideMaterial.getAdditionalRenderState().setFaceCullMode(FaceCullMode.Off);
        sides.setMaterial(sideMaterial);

        letters.attachChild(front);
        letters.attachChild(back);
        letters.attachChild(sides);
        return letters;
    }

    /** Recolours letters made by {@link #build}. */
    static void setColour(Node letters, ColorRGBA colour) {
        letters.depthFirstTraversal(spatial -> {
            if (spatial instanceof Geometry geometry) {
                geometry.getMaterial().setColor("Diffuse", colour);
            }
        });
    }

    // A white picture of the letters on a see-through background, covering exactly the outline's bounds.
    private static Texture2D picture(Shape outline, Rectangle2D bounds) {
        double scale = Math.min(PIXELS_PER_UNIT, MAX_TEXTURE / Math.max(bounds.getWidth(), bounds.getHeight()));
        int width = Math.max(1, (int) Math.ceil(bounds.getWidth() * scale));
        int height = Math.max(1, (int) Math.ceil(bounds.getHeight() * scale));
        BufferedImage image = new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = image.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.scale((double) width / bounds.getWidth(), (double) height / bounds.getHeight());
        g.translate(-bounds.getMinX(), -bounds.getMinY());
        g.setColor(Color.WHITE);
        g.fill(outline);
        g.dispose();
        Texture2D texture = new Texture2D(new AWTLoader().load(image, true));
        texture.setMagFilter(Texture.MagFilter.Bilinear);
        return texture;
    }

    // One wall for every straight piece of the outline, from the front face to the back face.
    private static Mesh sides(Shape outline, float half) {
        List<float[]> pieces = new ArrayList<>();
        double[] point = new double[6];
        double startX = 0;
        double startY = 0;
        double lastX = 0;
        double lastY = 0;
        PathIterator path = new FlatteningPathIterator(outline.getPathIterator(null), FLATNESS);
        while (!path.isDone()) {
            int type = path.currentSegment(point);
            if (type == PathIterator.SEG_MOVETO) {
                startX = lastX = point[0];
                startY = lastY = point[1];
            } else if (type == PathIterator.SEG_LINETO) {
                pieces.add(new float[] {(float) lastX, (float) lastY, (float) point[0], (float) point[1]});
                lastX = point[0];
                lastY = point[1];
            } else if (type == PathIterator.SEG_CLOSE) {
                pieces.add(new float[] {(float) lastX, (float) lastY, (float) startX, (float) startY});
                lastX = startX;
                lastY = startY;
            }
            path.next();
        }

        float[] positions = new float[pieces.size() * 12];
        float[] normals = new float[pieces.size() * 12];
        int[] indices = new int[pieces.size() * 6];
        for (int i = 0; i < pieces.size(); i++) {
            float[] piece = pieces.get(i);
            float[] normal = outwards(outline, piece);
            float x0 = piece[0] / FONT_SIZE;
            float y0 = -piece[1] / FONT_SIZE;
            float x1 = piece[2] / FONT_SIZE;
            float y1 = -piece[3] / FONT_SIZE;
            float[][] corners = {{x0, y0, half}, {x1, y1, half}, {x1, y1, -half}, {x0, y0, -half}};
            for (int c = 0; c < 4; c++) {
                int at = i * 12 + c * 3;
                System.arraycopy(corners[c], 0, positions, at, 3);
                // The outline's y points down; flip it like the positions.
                normals[at] = normal[0];
                normals[at + 1] = -normal[1];
                normals[at + 2] = 0;
            }
            int first = i * 4;
            System.arraycopy(new int[] {first, first + 1, first + 2, first, first + 2, first + 3}, 0, indices, i * 6, 6);
        }

        Mesh mesh = new Mesh();
        mesh.setBuffer(VertexBuffer.Type.Position, 3, positions);
        mesh.setBuffer(VertexBuffer.Type.Normal, 3, normals);
        mesh.setBuffer(VertexBuffer.Type.Index, 3, indices);
        mesh.updateBound();
        return mesh;
    }

    // The direction a wall faces: at right angles to its piece of outline, pointing out of the letter.
    // Fonts draw outer edges and holes in opposite directions, so rather than trust the direction,
    // test a point just to one side: if it is inside the letter, the wall faces the other way.
    private static float[] outwards(Shape outline, float[] piece) {
        float dx = piece[2] - piece[0];
        float dy = piece[3] - piece[1];
        float length = (float) Math.sqrt(dx * dx + dy * dy);
        if (length == 0) {
            return new float[] {0, 0};
        }
        float nx = dy / length;
        float ny = -dx / length;
        double midX = (piece[0] + piece[2]) / 2.0;
        double midY = (piece[1] + piece[3]) / 2.0;
        if (outline.contains(midX + nx * 0.3, midY + ny * 0.3)) {
            nx = -nx;
            ny = -ny;
        }
        return new float[] {nx, ny};
    }

    private static synchronized Font font() {
        if (font == null) {
            try (InputStream in = TextShape.class.getResourceAsStream("/Fonts/Inter-Medium.ttf")) {
                if (in == null) {
                    throw new IOException("Fonts/Inter-Medium.ttf is missing");
                }
                font = Font.createFont(Font.TRUETYPE_FONT, in).deriveFont(FONT_SIZE);
            } catch (IOException e) {
                throw new UncheckedIOException(e);
            } catch (FontFormatException e) {
                throw new IllegalStateException("The Inter font could not be read", e);
            }
        }
        return font;
    }
}
