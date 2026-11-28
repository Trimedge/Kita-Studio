package com.kitastudio.ui;

import com.jme3.math.ColorRGBA;
import com.jme3.scene.Spatial;
import com.simsilica.lemur.Panel;
import com.simsilica.lemur.component.QuadBackgroundComponent;
import com.simsilica.lemur.event.CursorButtonEvent;
import com.simsilica.lemur.event.CursorEventControl;
import com.simsilica.lemur.event.CursorMotionEvent;
import com.simsilica.lemur.event.DefaultCursorListener;

/** A thin strip on a dock's inner edge; dragging it sideways makes the dock wider or narrower. */
final class DockGrip {

    /** Straddles the dock's edge. */
    static final float WIDTH = 8f;
    private static final ColorRGBA HIDDEN = new ColorRGBA(0f, 0f, 0f, 0f);

    interface Drag {
        void to(float x);
    }

    private final Panel strip = new Panel();
    private final QuadBackgroundComponent look = new QuadBackgroundComponent(HIDDEN.clone());
    private final ColorRGBA shown = new ColorRGBA();
    private boolean hovered;
    private boolean dragging;

    DockGrip(Drag onDrag, Runnable onEnd) {
        strip.setBackground(look);
        // Lemur keeps sending moves to the strip while the button is held, even once the pointer is off it.
        CursorEventControl.addListenersToSpatial(strip, new DefaultCursorListener() {
            @Override
            public void cursorButtonEvent(CursorButtonEvent event, Spatial target, Spatial capture) {
                event.setConsumed();
                if (event.getButtonIndex() != 0) {
                    return;
                }
                dragging = event.isPressed();
                showState();
                if (!dragging) {
                    onEnd.run();
                }
            }

            @Override
            public void cursorMoved(CursorMotionEvent event, Spatial target, Spatial capture) {
                if (dragging) {
                    event.setConsumed();
                    onDrag.to(event.getX());
                }
            }

            @Override
            public void cursorEntered(CursorMotionEvent event, Spatial target, Spatial capture) {
                hovered = true;
                showState();
            }

            @Override
            public void cursorExited(CursorMotionEvent event, Spatial target, Spatial capture) {
                hovered = false;
                showState();
            }
        });
    }

    private void showState() {
        if (hovered || dragging) {
            shown.set(StudioStyle.ACCENT);
            shown.a = 0.6f;
            look.setColor(shown);
        } else {
            look.setColor(HIDDEN);
        }
    }

    Panel panel() {
        return strip;
    }
}
