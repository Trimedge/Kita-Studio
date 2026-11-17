package com.kitastudio.ui;

import com.jme3.input.MouseInput;
import com.jme3.math.ColorRGBA;
import com.jme3.math.FastMath;
import com.jme3.math.Vector2f;
import com.jme3.math.Vector3f;
import com.jme3.scene.Spatial;
import com.jme3.texture.Texture;
import com.jme3.texture.Texture2D;
import com.jme3.texture.plugins.AWTLoader;
import com.simsilica.lemur.Container;
import com.simsilica.lemur.HAlignment;
import com.simsilica.lemur.Insets3f;
import com.simsilica.lemur.Label;
import com.simsilica.lemur.component.IconComponent;
import com.simsilica.lemur.GuiGlobals;
import com.simsilica.lemur.Panel;
import com.simsilica.lemur.event.CursorButtonEvent;
import com.simsilica.lemur.event.CursorEventControl;
import com.simsilica.lemur.event.CursorMotionEvent;
import com.simsilica.lemur.event.DefaultCursorListener;
import java.awt.Color;
import java.awt.image.BufferedImage;
import java.util.Locale;
import java.util.function.Consumer;

/**
 * A colour wheel: the angle around the circle picks the hue (red, yellow, green, blue...), the distance
 * from the middle picks how strong the colour is, from white in the centre to the pure colour at the rim.
 * Click or drag on it; a small ring marks the chosen colour, and the hue and strength show underneath.
 *
 * There is no brightness control on purpose: a colour filter keeps the picture's brightness anyway
 * (see PostProcessing), so only hue and strength change what the filter does.
 */
final class ColourWheel {

    private static final float SIZE = 150f;
    private static final float MARKER = 16f;
    // Drawn at twice the size shown, so the edge stays smooth.
    private static final int PIXELS = (int) SIZE * 2;
    private static Texture2D wheelTexture;
    private static Texture2D markerTexture;

    private final Consumer<ColorRGBA> onPick;
    private final Label wheel;
    private final Label marker;
    private final Label readout;
    // Reused for every pick while dragging (AGENTS.md rule 3).
    private final ColorRGBA picked = new ColorRGBA();
    private final float[] hsb = new float[3];
    private boolean dragging;

    /**
     * Opens a colour wheel in a small window beside {@code dock} (to its right, or to its left), level with
     * {@code top} but never hanging off the bottom of the window. A click anywhere else closes it.
     */
    static void openBeside(String title, Panel dock, boolean onRight, float top, ColorRGBA start,
                           Consumer<ColorRGBA> onPick) {
        Container popover = new Container(StudioStyle.DIALOG);
        popover.addChild(new Label(title, StudioStyle.CARD_TITLE));
        new ColourWheel(popover, start, onPick);
        Vector3f size = popover.getPreferredSize();
        Vector3f corner = dock.getWorldTranslation();
        float x = onRight ? corner.x + dock.getSize().x + 10f : corner.x - size.x - 10f;
        popover.setLocalTranslation(x, Math.max(top, size.y + 40f), 0);
        GuiGlobals.getInstance().getPopupState().showPopup(popover);
    }

    /**
     * @param start  the colour to show first
     * @param onPick called with the new colour on every click and drag step; it is the same object
     *               each time, so copy it rather than keep it
     */
    ColourWheel(Container parent, ColorRGBA start, Consumer<ColorRGBA> onPick) {
        this.onPick = onPick;
        // The wheel, with the hue and tint written underneath.
        Container column = parent.addChild(new Container());

        wheel = column.addChild(new Label(""));
        // No insets on the wheel: they would shift the picture away from the corner pickAt() measures from.
        wheel.setInsets(new Insets3f(0, 0, 0, 0));
        wheel.setIcon(new IconComponent(wheelTexture(), new Vector2f(0.5f, 0.5f), 0f, 0f, 0.01f, false));
        wheel.setPreferredSize(new Vector3f(SIZE, SIZE, 0));
        CursorEventControl.addListenersToSpatial(wheel, new WheelListener());

        // The ring sits on top of the wheel; it is attached directly, so the wheel's layout leaves it be.
        marker = new Label("");
        marker.setInsets(new Insets3f(0, 0, 0, 0));
        marker.setIcon(new IconComponent(markerTexture(), new Vector2f(0.5f, 0.5f), 0f, 0f, 0.01f, false));
        marker.setPreferredSize(new Vector3f(MARKER, MARKER, 0));
        // No layout manages the ring, and Lemur only sizes panels that a layout (or the screen) holds,
        // so it is given its size directly.
        marker.setSize(new Vector3f(MARKER, MARKER, 0));
        wheel.attachChild(marker);

        readout = column.addChild(new Label("", StudioStyle.HINT));
        readout.setTextHAlignment(HAlignment.Center);
        readout.setInsets(new Insets3f(8, 0, 0, 0));

        Color.RGBtoHSB(channel(start.r), channel(start.g), channel(start.b), hsb);
        show(hsb[0], hsb[1]);
    }

    // Turns a point on the screen into a hue and strength, and passes the colour on.
    private void pickAt(float screenX, float screenY) {
        Vector3f corner = wheel.getWorldTranslation();
        float radius = SIZE / 2f;
        // From the wheel's centre, with up as positive (screen y already counts upwards).
        float dx = screenX - corner.x - radius;
        float dy = screenY - (corner.y - radius);
        float hue = FastMath.atan2(dy, dx) / FastMath.TWO_PI;
        if (hue < 0) {
            hue += 1f;
        }
        float strength = Math.min(1f, FastMath.sqrt(dx * dx + dy * dy) / radius);
        show(hue, strength);

        int rgb = Color.HSBtoRGB(hue, strength, 1f);
        picked.set(((rgb >> 16) & 0xFF) / 255f, ((rgb >> 8) & 0xFF) / 255f, (rgb & 0xFF) / 255f, 1f);
        onPick.accept(picked);
    }

    // Moves the ring to a hue and strength, and updates the numbers beside the wheel.
    private void show(float hue, float strength) {
        float radius = SIZE / 2f;
        float angle = hue * FastMath.TWO_PI;
        float x = radius + FastMath.cos(angle) * strength * radius;
        float y = radius - FastMath.sin(angle) * strength * radius;
        // Lemur panels hang down from their top-left corner, so "down" is negative y.
        marker.setLocalTranslation(x - MARKER / 2f, -(y - MARKER / 2f), 1f);
        readout.setText(String.format(Locale.ROOT, "Hue %.0f\u00B0  \u00B7  Tint %.0f%%", hue * 360f, strength * 100f));
    }

    private static int channel(float value) {
        return Math.round(FastMath.clamp(value, 0f, 1f) * 255f);
    }

    // Press to pick, keep holding and move to drag; Lemur keeps sending moves while the button is held.
    private final class WheelListener extends DefaultCursorListener {

        @Override
        public void cursorButtonEvent(CursorButtonEvent event, Spatial target, Spatial capture) {
            if (event.getButtonIndex() != MouseInput.BUTTON_LEFT) {
                return;
            }
            event.setConsumed();
            dragging = event.isPressed();
            if (dragging) {
                pickAt(event.getX(), event.getY());
            }
        }

        @Override
        public void cursorMoved(CursorMotionEvent event, Spatial target, Spatial capture) {
            if (dragging) {
                pickAt(event.getX(), event.getY());
                event.setConsumed();
            }
        }
    }

    // ----- Pictures, drawn once and shared -----

    private static Texture2D wheelTexture() {
        if (wheelTexture == null) {
            BufferedImage picture = new BufferedImage(PIXELS, PIXELS, BufferedImage.TYPE_INT_ARGB);
            float radius = PIXELS / 2f;
            for (int py = 0; py < PIXELS; py++) {
                for (int px = 0; px < PIXELS; px++) {
                    float dx = px + 0.5f - radius;
                    float dy = radius - (py + 0.5f);
                    float distance = FastMath.sqrt(dx * dx + dy * dy);
                    // Fade out over the last pixel, for a smooth round edge.
                    float alpha = FastMath.clamp(radius - distance, 0f, 1f);
                    if (alpha <= 0f) {
                        continue;
                    }
                    float hue = FastMath.atan2(dy, dx) / FastMath.TWO_PI;
                    int rgb = Color.HSBtoRGB(hue < 0 ? hue + 1f : hue, Math.min(1f, distance / radius), 1f);
                    picture.setRGB(px, py, ((int) (alpha * 255) << 24) | (rgb & 0xFFFFFF));
                }
            }
            wheelTexture = smooth(picture);
        }
        return wheelTexture;
    }

    // A white ring with a dark edge, visible on every colour of the wheel.
    private static Texture2D markerTexture() {
        if (markerTexture == null) {
            int size = (int) MARKER * 2;
            BufferedImage picture = new BufferedImage(size, size, BufferedImage.TYPE_INT_ARGB);
            java.awt.Graphics2D g = picture.createGraphics();
            g.setRenderingHint(java.awt.RenderingHints.KEY_ANTIALIASING, java.awt.RenderingHints.VALUE_ANTIALIAS_ON);
            g.setStroke(new java.awt.BasicStroke(6f));
            g.setColor(new Color(0, 0, 0, 140));
            g.drawOval(4, 4, size - 8, size - 8);
            g.setStroke(new java.awt.BasicStroke(3f));
            g.setColor(Color.WHITE);
            g.drawOval(4, 4, size - 8, size - 8);
            g.dispose();
            markerTexture = smooth(picture);
        }
        return markerTexture;
    }

    private static Texture2D smooth(BufferedImage picture) {
        Texture2D texture = new Texture2D(new AWTLoader().load(picture, true));
        texture.setMinFilter(Texture.MinFilter.BilinearNoMipMaps);
        texture.setMagFilter(Texture.MagFilter.Bilinear);
        return texture;
    }
}
