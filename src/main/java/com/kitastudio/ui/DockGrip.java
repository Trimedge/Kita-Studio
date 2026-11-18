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

    /** How wide the strip is, in pixels; it straddles the dock's edge. */
    static final float WIDTH = 8f;
    private static final ColorRGBA HIDDEN = new ColorRGBA(0f, 0f, 0f, 0f);
    private static final ColorRGBA SHOWN = new ColorRGBA(StudioStyle.ACCENT.r, StudioStyle.ACCENT.g,
            StudioStyle.ACCENT.b, 0.6f);

    /** Told where the pointer is while the strip is dragged. */
    interface Drag {
        /** @param x the pointer's distance from the window's left edge, in pixels */
        void to(float x);
    }

    private final Panel strip = new Panel();
    private final QuadBackgroundComponent look = new QuadBackgroundComponent(HIDDEN.clone());
    private boolean hovered;
    private boolean dragging;

    /** @param onEnd called once the button is let go, for example to remember the new width */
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

    // Purple while the pointer is over it or dragging, so the user can find the edge; invisible otherwise.
    private void showState() {
        look.setColor(hovered || dragging ? SHOWN : HIDDEN);
    }

    /** The strip, which Workspace places along the dock's edge and removes with the dock. */
    Panel panel() {
        return strip;
    }
}
