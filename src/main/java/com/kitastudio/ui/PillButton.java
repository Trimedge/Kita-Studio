package com.kitastudio.ui;

import java.awt.Color;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import javax.swing.JButton;

/**
 * A rounded Swing button in the studio's look. Swing's own buttons follow the operating system's
 * theme, so this one paints itself: a rounded shape and centred text.
 */
class PillButton extends JButton {

    /** The looks a button can have, matching the sidebar's buttons. */
    enum Look {
        /** The main action: black with white text. */
        PRIMARY,
        /** An ordinary button: light grey. */
        SOFT,
        /** A picked option: light purple with purple text. */
        CHOSEN,
        /** Text only, for minor actions such as "Quit". */
        QUIET
    }

    private static final int HEIGHT = 36;
    private static final int RADIUS = 10;

    private Look look;

    PillButton(String text, Look look) {
        super(text);
        this.look = look;
        setFont(LaunchStyle.medium(13f));
        // Turn off Swing's own painting; paintComponent below draws everything.
        setContentAreaFilled(false);
        setBorderPainted(false);
        setFocusPainted(false);
        setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
    }

    void setLook(Look look) {
        this.look = look;
        repaint();
    }

    @Override
    public Dimension getPreferredSize() {
        FontMetrics metrics = getFontMetrics(getFont());
        return new Dimension(metrics.stringWidth(getText()) + 32, HEIGHT);
    }

    @Override
    protected void paintComponent(Graphics graphics) {
        Graphics2D g = (Graphics2D) graphics.create();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);

        Color fill = fillColour();
        if (fill != null) {
            g.setColor(fill);
            int radius = look == Look.PRIMARY ? HEIGHT : RADIUS * 2;
            g.fillRoundRect(0, 0, getWidth(), getHeight(), radius, radius);
        }

        // Centre the text: horizontally by its width, vertically by the letters' height above the baseline.
        FontMetrics metrics = g.getFontMetrics(getFont());
        int x = (getWidth() - metrics.stringWidth(getText())) / 2;
        int y = (getHeight() + metrics.getAscent() - metrics.getDescent()) / 2;
        g.setColor(textColour());
        g.setFont(getFont());
        g.drawString(getText(), x, y);
        g.dispose();
    }

    private Color fillColour() {
        boolean hover = getModel().isRollover() && isEnabled();
        return switch (look) {
            case PRIMARY -> hover ? new Color(0x2A2A2A) : LaunchStyle.INK;
            case SOFT -> hover ? new Color(0xE4E4E4) : LaunchStyle.SOFT;
            case CHOSEN -> LaunchStyle.ACCENT_TINT;
            case QUIET -> null;
        };
    }

    private Color textColour() {
        if (!isEnabled()) {
            return new Color(0xB5B5B5);
        }
        return switch (look) {
            case PRIMARY -> Color.WHITE;
            case CHOSEN -> LaunchStyle.ACCENT;
            case QUIET -> getModel().isRollover() ? LaunchStyle.INK : LaunchStyle.MUTED;
            case SOFT -> getModel().isRollover() ? LaunchStyle.ACCENT : LaunchStyle.INK;
        };
    }
}
