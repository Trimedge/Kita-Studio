package com.kitastudio.ui;

import com.simsilica.lemur.Axis;
import com.simsilica.lemur.Container;
import com.simsilica.lemur.DefaultRangedValueModel;
import com.simsilica.lemur.FillMode;
import com.simsilica.lemur.Panel;
import com.simsilica.lemur.RangedValueModel;
import com.simsilica.lemur.Slider;
import com.simsilica.lemur.component.SpringGridLayout;
import com.simsilica.lemur.core.VersionedReference;
import java.util.function.IntFunction;

/**
 * A list that shows a few rows at a time, with a scroll bar when there are more.
 * Lemur has no ready-made scrolling list, so this builds one from a column of rows and a vertical slider.
 * The rows themselves are made by the caller, so any list (props, lights, backdrops) can use it.
 */
final class ScrollingList {

    private final int visibleRows;
    private final Container box;
    private final Container rows;
    private final Slider scrollBar;
    private final RangedValueModel position;
    // Lemur sliders do not call us back; update() checks each frame whether it moved.
    private final VersionedReference<Double> scrolled;

    private int count;
    private IntFunction<Panel> rowMaker = index -> null;
    // Index of the first row shown.
    private int first;

    ScrollingList(Container parent, int visibleRows) {
        this.visibleRows = visibleRows;
        // Rows on the left take all the width; the scroll bar on the right keeps its own.
        box = parent.addChild(new Container(new SpringGridLayout(Axis.X, Axis.Y, FillMode.First, FillMode.Even)));
        rows = box.addChild(new Container());
        position = new DefaultRangedValueModel(0, 0, 0);
        scrollBar = new Slider(position, Axis.Y, StudioStyle.SCROLL_BAR, StudioStyle.NAME);
        scrolled = position.createReference();
    }

    /**
     * Shows {@code count} rows; {@code rowMaker} builds the row for a given index when it comes into view.
     * Call again whenever the list changes.
     */
    void show(int count, IntFunction<Panel> rowMaker) {
        this.count = count;
        this.rowMaker = rowMaker;
        int hidden = Math.max(0, count - visibleRows);
        first = Math.min(first, hidden);
        // Only show the scroll bar when something is hidden.
        if (hidden > 0 && scrollBar.getParent() == null) {
            box.addChild(scrollBar);
        } else if (hidden == 0) {
            scrollBar.removeFromParent();
        }
        position.setMaximum(hidden);
        syncScrollBar();
        rebuildRows();
    }

    /** Scrolls just far enough that row {@code index} is visible. */
    void scrollTo(int index) {
        if (index < first) {
            first = index;
        } else if (index >= first + visibleRows) {
            first = index - visibleRows + 1;
        }
        syncScrollBar();
        rebuildRows();
    }

    /** Call every frame: follows the scroll bar when the user drags it. */
    void update() {
        if (scrolled.update()) {
            // A vertical slider counts upwards, but lists read downwards: top of the bar is the first row.
            first = (int) Math.round(position.getMaximum() - position.getValue());
            rebuildRows();
        }
    }

    // Moves the scroll bar to match the first row shown, without treating that as the user scrolling.
    private void syncScrollBar() {
        position.setValue(position.getMaximum() - first);
        scrolled.update();
    }

    private void rebuildRows() {
        rows.clearChildren();
        int last = Math.min(count, first + visibleRows);
        for (int i = first; i < last; i++) {
            rows.addChild(rowMaker.apply(i));
        }
    }
}
