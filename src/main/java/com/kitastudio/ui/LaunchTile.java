package com.kitastudio.ui;

import java.awt.BasicStroke;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.Shape;
import java.awt.geom.RoundRectangle2D;
import java.awt.image.BufferedImage;
import javax.swing.JButton;

/**
 * A clickable card in the launch window: a picture on top, a title and a grey caption below.
 * Used for the "start a new scene" shapes and for recent scenes, like the file tiles on the home
 * screens of Illustrator or Inkscape. It paints itself, like {@link PillButton}.
 */
class LaunchTile extends JButton {

    private static final int RADIUS = 14;
    private static final int PADDING = 10;
    private static final int TEXT_HEIGHT = 44;

    private final BufferedImage picture;
    private final int pictureWidth;
    private final int pictureHeight;
    private final String caption;

    /**
     * @param picture shown filling a {@code pictureWidth} x {@code pictureHeight} area; it is cropped
     *                around its centre when its shape differs. May be null for an empty grey area.
     */
    LaunchTile(BufferedImage picture, int pictureWidth, int pictureHeight, String title, String caption) {
        super(title);
        this.picture = picture;
        this.pictureWidth = pictureWidth;
        this.pictureHeight = pictureHeight;
        this.caption = caption;
        setFont(LaunchStyle.medium(13f));
        setContentAreaFilled(false);
        setBorderPainted(false);
        setFocusPainted(false);
        setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        setToolTipText(title);
    }

    @Override
    public Dimension getPreferredSize() {
        return new Dimension(pictureWidth + PADDING * 2, pictureHeight + PADDING * 2 + TEXT_HEIGHT);
    }

    @Override
    public Dimension getMaximumSize() {
        return getPreferredSize();
    }

    @Override
    protected void paintComponent(Graphics graphics) {
        Graphics2D g = (Graphics2D) graphics.create();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);

        // The white card, with a purple ring while the mouse is over it.
        g.setColor(LaunchStyle.CARD);
        g.fillRoundRect(0, 0, getWidth(), getHeight(), RADIUS * 2, RADIUS * 2);
        if (getModel().isRollover()) {
            g.setColor(LaunchStyle.ACCENT);
            g.setStroke(new BasicStroke(2f));
            g.drawRoundRect(1, 1, getWidth() - 3, getHeight() - 3, RADIUS * 2, RADIUS * 2);
        }

        paintPicture(g);

        // Title and caption, cut short with "..." when they are too long for the card.
        int textWidth = getWidth() - PADDING * 2;
        int y = PADDING + pictureHeight + 20;
        g.setFont(getFont());
        g.setColor(LaunchStyle.INK);
        g.drawString(fit(getText(), g.getFontMetrics(), textWidth), PADDING, y);
        if (caption != null) {
            g.setFont(LaunchStyle.regular(12f));
            g.setColor(LaunchStyle.MUTED);
            g.drawString(fit(caption, g.getFontMetrics(), textWidth), PADDING, y + 18);
        }
        g.dispose();
    }

    private void paintPicture(Graphics2D g) {
        Shape area = new RoundRectangle2D.Float(PADDING, PADDING, pictureWidth, pictureHeight, 10, 10);
        g.setColor(LaunchStyle.SOFT);
        g.fill(area);
        if (picture == null) {
            return;
        }
        // Scale the picture so it covers the whole area, then cut off what sticks out (like a photo frame).
        float scale = Math.max((float) pictureWidth / picture.getWidth(), (float) pictureHeight / picture.getHeight());
        int width = Math.round(picture.getWidth() * scale);
        int height = Math.round(picture.getHeight() * scale);
        Graphics2D clipped = (Graphics2D) g.create();
        clipped.clip(area);
        clipped.drawImage(picture, PADDING + (pictureWidth - width) / 2, PADDING + (pictureHeight - height) / 2,
                width, height, null);
        clipped.dispose();
    }

    private static String fit(String text, FontMetrics metrics, int width) {
        if (metrics.stringWidth(text) <= width) {
            return text;
        }
        String shortened = text;
        while (!shortened.isEmpty() && metrics.stringWidth(shortened + "\u2026") > width) {
            shortened = shortened.substring(0, shortened.length() - 1);
        }
        return shortened + "\u2026";
    }
}
