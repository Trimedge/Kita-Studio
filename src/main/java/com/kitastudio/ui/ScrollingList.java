package com.kitastudio.ui;

import com.jme3.input.MouseInput;
import com.jme3.input.event.MouseButtonEvent;
import com.jme3.input.event.MouseMotionEvent;
import com.jme3.scene.Node;
import com.jme3.scene.Spatial;
import com.simsilica.lemur.Axis;
import com.simsilica.lemur.Container;
import com.simsilica.lemur.DefaultRangedValueModel;
import com.simsilica.lemur.FillMode;
import com.simsilica.lemur.Panel;
import com.simsilica.lemur.RangedValueModel;
import com.simsilica.lemur.Slider;
import com.simsilica.lemur.component.SpringGridLayout;
import com.simsilica.lemur.core.VersionedReference;
import com.simsilica.lemur.event.MouseEventControl;
import com.simsilica.lemur.event.MouseListener;
import java.util.function.BiConsumer;
import java.util.function.IntFunction;

/** A Lemur list showing a few rows at a time, with a scroll bar and mouse-wheel scrolling. */
final class ScrollingList {

    private final int visibleRows;
    private final Container box;
    private final Container rows;
    private final Slider scrollBar;
    private final RangedValueModel position;
    // Lemur sliders do not call us back; update() checks each frame whether it moved.
    private final VersionedReference<Double> scrolled;
    private final MouseListener wheel = new WheelListener();
    private BiConsumer<Integer, Integer> onDrag;
    private int dragFrom = -1;

    private int count;
    private IntFunction<Panel> rowMaker = index -> null;
    private int first;

    ScrollingList(Container parent, int visibleRows) {
        this.visibleRows = visibleRows;
        box = parent.addChild(new Container(new SpringGridLayout(Axis.X, Axis.Y, FillMode.First, FillMode.Even)));
        rows = box.addChild(new Container());
        position = new DefaultRangedValueModel(0, 0, 0);
        scrollBar = new Slider(position, Axis.Y, StudioStyle.SCROLL_BAR, StudioStyle.NAME);
        scrolled = position.createReference();
        MouseEventControl.addListenersToSpatial(box, wheel);
        listenForWheel(scrollBar);
    }

    void setOnDrag(BiConsumer<Integer, Integer> onDrag) {
        this.onDrag = onDrag;
    }

    void show(int count, IntFunction<Panel> rowMaker) {
        this.count = count;
        this.rowMaker = rowMaker;
        int hidden = Math.max(0, count - visibleRows);
        first = Math.min(first, hidden);
        if (hidden > 0 && scrollBar.getParent() == null) {
            box.addChild(scrollBar);
        } else if (hidden == 0) {
            scrollBar.removeFromParent();
        }
        position.setMaximum(hidden);
        syncScrollBar();
        rebuildRows();
    }

    void scrollTo(int index) {
        if (index < first) {
            first = index;
        } else if (index >= first + visibleRows) {
            first = index - visibleRows + 1;
        }
        syncScrollBar();
        rebuildRows();
    }

    void update() {
        if (scrolled.update()) {
            // A vertical slider counts upwards; lists read downwards.
            first = (int) Math.round(position.getMaximum() - position.getValue());
            rebuildRows();
        }
    }

    private void scrollBy(int rowCount) {
        int newFirst = Math.max(0, Math.min(Math.max(0, count - visibleRows), first + rowCount));
        if (newFirst != first) {
            first = newFirst;
            syncScrollBar();
            rebuildRows();
        }
    }

    private void syncScrollBar() {
        position.setValue(position.getMaximum() - first);
        scrolled.update();
    }

    private void rebuildRows() {
        rows.clearChildren();
        int last = Math.min(count, first + visibleRows);
        for (int i = first; i < last; i++) {
            Panel row = rows.addChild(rowMaker.apply(i));
            listenForWheel(row);
        }
    }

    // Wheel events go to the nearest listening part (often a button), so add the listener to every one inside.
    private void listenForWheel(Spatial spatial) {
        MouseEventControl control = spatial.getControl(MouseEventControl.class);
        if (control != null) {
            control.addMouseListener(wheel);
        }
        if (spatial instanceof Node node) {
            for (Spatial child : node.getChildren()) {
                listenForWheel(child);
            }
        }
    }

    private int rowAt(float y) {
        int index = first;
        for (Spatial child : rows.getChildren()) {
            if (child instanceof Panel row) {
                float top = row.getWorldTranslation().y;
                if (y <= top && y >= top - row.getSize().y) {
                    return index;
                }
                index++;
            }
        }
        return -1;
    }

    // Wheel up (a positive change) shows earlier rows; also tracks row dragging.
    private final class WheelListener implements MouseListener {

        @Override
        public void mouseMoved(MouseMotionEvent event, Spatial target, Spatial capture) {
            if (event.getDeltaWheel() != 0) {
                scrollBy(event.getDeltaWheel() > 0 ? -1 : 1);
                event.setConsumed();
            }
        }

        @Override
        public void mouseButtonEvent(MouseButtonEvent event, Spatial target, Spatial capture) {
            // Not consumed: the rows' buttons still get their clicks.
            if (onDrag == null || event.getButtonIndex() != MouseInput.BUTTON_LEFT) {
                return;
            }
            if (event.isPressed()) {
                dragFrom = rowAt(event.getY());
                return;
            }
            int from = dragFrom;
            dragFrom = -1;
            int to = rowAt(event.getY());
            if (from >= 0 && to >= 0 && from != to) {
                onDrag.accept(from, to);
            }
        }

        @Override
        public void mouseEntered(MouseMotionEvent event, Spatial target, Spatial capture) {
        }

        @Override
        public void mouseExited(MouseMotionEvent event, Spatial target, Spatial capture) {
        }
    }
}
