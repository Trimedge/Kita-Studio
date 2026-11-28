package com.kitastudio.ui;

import com.jme3.app.Application;
import com.jme3.input.event.MouseButtonEvent;
import com.jme3.input.event.MouseMotionEvent;
import com.jme3.math.Vector3f;
import com.jme3.renderer.Camera;
import com.jme3.renderer.ViewPort;
import com.jme3.renderer.queue.GuiComparator;
import com.jme3.renderer.queue.RenderQueue.Bucket;
import com.jme3.scene.Node;
import com.jme3.scene.Spatial;
import com.simsilica.lemur.Axis;
import com.simsilica.lemur.Container;
import com.simsilica.lemur.DefaultRangedValueModel;
import com.simsilica.lemur.FillMode;
import com.simsilica.lemur.Panel;
import com.simsilica.lemur.RangedValueModel;
import com.simsilica.lemur.Slider;
import com.simsilica.lemur.component.QuadBackgroundComponent;
import com.simsilica.lemur.component.SpringGridLayout;
import com.simsilica.lemur.core.VersionedReference;
import com.simsilica.lemur.event.MouseAppState;
import com.simsilica.lemur.event.MouseEventControl;
import com.simsilica.lemur.event.MouseListener;
import com.simsilica.lemur.event.PickState;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import java.util.concurrent.CopyOnWriteArrayList;

/** A dock page that scrolls; Lemur cannot clip, so it is drawn by its own view cut to the space. */
final class ScrollingPage {

    private static final float BAR_WIDTH = 14f;
    private static final float BAR_GAP = 6f;
    // The engine counts 120 per click, and Lemur adds up the clicks between its samples.
    private static final float WHEEL_STEP = 48f;
    private static final float WHEEL_UNITS_PER_CLICK = 120f;
    // The camera looks down at the page from this height; the page's layers sit just above z = 0.
    private static final float CAMERA_HEIGHT = 500f;
    private static final List<ScrollingPage> LIVE = new CopyOnWriteArrayList<>();

    private final Camera camera;
    private final Camera screen;
    private final ViewPort view;
    private final Node root = new Node("Scrolling page");
    // The strut gives the width, since Lemur sizes a top-level panel to its contents.
    private final Container holder =
            new Container(new SpringGridLayout(Axis.Y, Axis.X, FillMode.None, FillMode.Even));
    private final Container strut = new Container();
    private final RangedValueModel position = new DefaultRangedValueModel(0, 0, 0);
    private final Slider scrollBar = new Slider(position, Axis.Y, StudioStyle.SCROLL_BAR, StudioStyle.NAME);
    // Lemur sliders do not call us back; update() checks each frame whether it moved.
    private final VersionedReference<Double> scrolled = position.createReference();
    // Reused (AGENTS.md rule 3).
    private final Vector3f cameraSpot = new Vector3f();
    // Lemur keeps the vector given as a preferred size, so each part needs its own.
    private final Vector3f barSize = new Vector3f();
    private final Vector3f strutSize = new Vector3f();
    private final Map<Panel, Integer> pageVersions = new WeakHashMap<>();

    private Panel page;
    private float strutWidth = -1f;
    private float scroll;
    private float maxScroll = -1f;
    private float areaX;
    private float areaY;
    private float areaWidth;
    private float areaHeight;

    /** Create every ScrollingPage before {@link PopupLayer}: views draw in the order they are made. */
    ScrollingPage(Application app) {
        LIVE.add(this);
        camera = new Camera(1, 1);
        camera.setParallelProjection(true);
        camera.lookAtDirection(new Vector3f(0, 0, -1), Vector3f.UNIT_Y);
        screen = app.getGuiViewPort().getCamera();
        view = app.getRenderManager().createPostView("Scrolling page", camera);
        view.setClearFlags(true, true, false);
        view.setBackgroundColor(StudioStyle.CANVAS);
        view.getQueue().setGeometryComparator(Bucket.Opaque, new GuiComparator());
        view.getQueue().setGeometryComparator(Bucket.Transparent, new GuiComparator());
        view.attachScene(root);
        view.setEnabled(false);

        // A background in the dock's colour, so the gaps between cards also catch the wheel. {@link #refresh}
        // replaces it when the theme changes.
        holder.setBackground(new QuadBackgroundComponent(StudioStyle.CANVAS));
        holder.addChild(strut);
        MouseEventControl.addListenersToSpatial(holder, new PageListener());
        // In the interface layer, added after the interface itself, so Lemur tries the page first.
        app.getStateManager().getState(MouseAppState.class).addCollisionRoot(root, view, PickState.PICK_LAYER_GUI);
    }

    static void refreshAll() {
        for (ScrollingPage each : LIVE) {
            each.refresh();
        }
    }

    private void refresh() {
        view.setBackgroundColor(StudioStyle.CANVAS);
        holder.setBackground(new QuadBackgroundComponent(StudioStyle.CANVAS));
        StudioStyle.refreshTree(holder);      // holder is detached while the dock is closed, so go there directly
        StudioStyle.refreshTree(scrollBar);   // detached while nothing scrolls
        if (page != null) {
            pageVersions.put(page, StudioStyle.themeVersion());
        }
    }

    void show(Panel newPage) {
        if (page != null) {
            holder.removeChild(page);
        }
        page = newPage;
        int version = StudioStyle.themeVersion();
        if (pageVersions.getOrDefault(newPage, 0) != version) {
            StudioStyle.refreshTree(newPage);   // built before a theme switch and not shown since
        }
        pageVersions.put(newPage, version);
        holder.addChild(page);
        scroll = 0f;
        syncScrollBar();
    }

    /** Call every frame with the area (screen pixels from the bottom left); zero height hides it. */
    void update(float x, float y, float width, float height, float tpf) {
        if (width <= 0 || height <= 0) {
            if (holder.getParent() != null) {
                root.detachAllChildren();
                view.setEnabled(false);
            }
            return;
        }
        if (holder.getParent() == null) {
            root.attachChild(holder);
            view.setEnabled(true);
        }
        if (x != areaX || y != areaY || width != areaWidth || height != areaHeight) {
            placeCamera(x, y, width, height);
        }

        float newMax = Math.max(0f, holder.getSize().y - height);
        if (newMax != maxScroll) {
            maxScroll = newMax;
            showScrollBar(maxScroll > 0f);
            position.setMaximum(maxScroll);
            scroll = Math.min(scroll, maxScroll);
            syncScrollBar();
        }
        if (scrolled.update()) {
            // A vertical slider counts upwards; the top of the bar is the top of the page.
            scroll = (float) (position.getMaximum() - position.getValue());
        }
        holder.setLocalTranslation(areaX, areaY + areaHeight + scroll, 0f);
        root.updateLogicalState(tpf);
    }

    void render() {
        root.updateGeometricState();
    }

    // World units are screen pixels, as in the interface: the camera sees exactly the area, drawn in place.
    private void placeCamera(float x, float y, float width, float height) {
        areaX = x;
        areaY = y;
        areaWidth = width;
        areaHeight = height;
        int screenWidth = screen.getWidth();
        int screenHeight = screen.getHeight();
        camera.resize(screenWidth, screenHeight, false);
        camera.setViewPort(x / screenWidth, (x + width) / screenWidth, y / screenHeight, (y + height) / screenHeight);
        camera.setFrustum(1f, CAMERA_HEIGHT * 2f, -width / 2f, width / 2f, height / 2f, -height / 2f);
        camera.setLocation(cameraSpot.set(x + width / 2f, y + height / 2f, CAMERA_HEIGHT));
        scrollBar.setLocalTranslation(x + width - BAR_WIDTH, y + height, 1f);
        scrollBar.setPreferredSize(barSize.set(BAR_WIDTH, height, 0f));
        showScrollBar(maxScroll > 0f);
    }

    private void showScrollBar(boolean shown) {
        if (shown && scrollBar.getParent() == null) {
            root.attachChild(scrollBar);
        } else if (!shown) {
            scrollBar.removeFromParent();
        }
        float width = areaWidth - (shown ? BAR_WIDTH + BAR_GAP : 0f);
        if (width != strutWidth) {
            strutWidth = width;
            strut.setPreferredSize(strutSize.set(width, 0f, 0f));
        }
    }

    private void scrollBy(float pixels) {
        float newScroll = Math.max(0f, Math.min(Math.max(0f, maxScroll), scroll + pixels));
        if (newScroll != scroll) {
            scroll = newScroll;
            syncScrollBar();
        }
    }

    private void syncScrollBar() {
        position.setValue(position.getMaximum() - scroll);
        scrolled.update();
    }

    // Gets what the page itself leaves: wheel clicks scroll, and clicks stop here so the 3D view never sees them.
    private final class PageListener implements MouseListener {

        @Override
        public void mouseButtonEvent(MouseButtonEvent event, Spatial target, Spatial capture) {
            event.setConsumed();
        }

        @Override
        public void mouseMoved(MouseMotionEvent event, Spatial target, Spatial capture) {
            if (event.getDeltaWheel() != 0 && !event.isConsumed()) {
                scrollBy(-event.getDeltaWheel() / WHEEL_UNITS_PER_CLICK * WHEEL_STEP);
                event.setConsumed();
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
