package com.kitastudio.ui;

import java.awt.Color;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.LayoutManager;
import java.awt.RenderingHints;
import javax.swing.BorderFactory;
import javax.swing.JPanel;

/**
 * A Swing panel with rounded corners, used for the white cards in the launch window.
 * Swing panels are square, so this one paints its own background.
 */
class RoundedPanel extends JPanel {

    private static final int RADIUS = 16;
    private static final int PADDING = 18;

    private final Color fill;

    RoundedPanel(LayoutManager layout, Color fill) {
        super(layout);
        this.fill = fill;
        // Not opaque: the corners outside the rounded shape must show what is behind the card.
        setOpaque(false);
        setBorder(BorderFactory.createEmptyBorder(PADDING, PADDING, PADDING, PADDING));
    }

    @Override
    protected void paintComponent(Graphics graphics) {
        Graphics2D g = (Graphics2D) graphics.create();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setColor(fill);
        g.fillRoundRect(0, 0, getWidth(), getHeight(), RADIUS * 2, RADIUS * 2);
        g.dispose();
        super.paintComponent(graphics);
    }
}
