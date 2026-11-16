package com.kitastudio.ui;

import java.awt.Dimension;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.plaf.basic.BasicScrollBarUI;

/**
 * A thin rounded scroll bar for the launch window, in place of Swing's boxy default:
 * no arrow buttons, no track, just a grey handle that darkens under the mouse.
 */
class SlimScrollBarUI extends BasicScrollBarUI {

    private static final int WIDTH = 10;

    @Override
    public Dimension getPreferredSize(JComponent component) {
        return new Dimension(WIDTH, WIDTH);
    }

    @Override
    protected JButton createDecreaseButton(int orientation) {
        return noButton();
    }

    @Override
    protected JButton createIncreaseButton(int orientation) {
        return noButton();
    }

    @Override
    protected void paintTrack(Graphics graphics, JComponent component, Rectangle bounds) {
        // No track: the page shows through.
    }

    @Override
    protected void paintThumb(Graphics graphics, JComponent component, Rectangle bounds) {
        if (bounds.isEmpty()) {
            return;
        }
        Graphics2D g = (Graphics2D) graphics.create();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setColor(isThumbRollover() ? LaunchStyle.MUTED : new java.awt.Color(0xC8C8C8));
        int inset = 2;
        int width = bounds.width - inset * 2;
        g.fillRoundRect(bounds.x + inset, bounds.y + inset, width, bounds.height - inset * 2, width, width);
        g.dispose();
    }

    // Swing still asks for arrow buttons; a zero-sized one takes no room.
    private static JButton noButton() {
        JButton button = new JButton();
        button.setPreferredSize(new Dimension(0, 0));
        return button;
    }
}
