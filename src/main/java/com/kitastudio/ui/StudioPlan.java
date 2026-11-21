package com.kitastudio.ui;

import com.jme3.math.Vector3f;
import com.jme3.scene.Node;
import com.jme3.scene.Spatial;
import com.jme3.texture.Image;
import com.jme3.texture.Texture;
import com.jme3.texture.Texture2D;
import com.jme3.texture.image.ColorSpace;
import com.jme3.util.BufferUtils;
import com.kitastudio.camera.StudioCamera;
import com.kitastudio.lights.StudioLight;
import com.kitastudio.scene.Prop;
import com.simsilica.lemur.Button;
import com.simsilica.lemur.Container;
import com.simsilica.lemur.Label;
import com.simsilica.lemur.Panel;
import com.simsilica.lemur.component.QuadBackgroundComponent;
import com.simsilica.lemur.event.CursorButtonEvent;
import com.simsilica.lemur.event.CursorEventControl;
import com.simsilica.lemur.event.CursorMotionEvent;
import com.simsilica.lemur.event.DefaultCursorListener;
import com.simsilica.lemur.event.DefaultMouseListener;
import com.simsilica.lemur.event.MouseEventControl;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.awt.image.DataBufferInt;
import java.nio.ByteBuffer;
import java.util.ArrayList;
import java.util.List;

/** The Plan panel over the 3D view: the studio from above, redrawn when something changes; lights and objects drag. */
final class StudioPlan {

    private static final float MARGIN = 12f;
    private static final float MIN_WIDTH = 300f;
    private static final float MAX_WIDTH = 520f;
    private static final float VIEW_SHARE = 0.42f;
    // Drawing height for each pixel of width.
    private static final float SHAPE = 0.8f;
    // At most 20 redraws a second while something moves; each one draws the plan and sends it to the graphics card.
    private static final float REDRAW_GAP = 0.05f;
    // Each wheel click zooms by a fifth; the engine counts 120 for a click, touchpads send parts of one.
    private static final float ZOOM_STEP = 1.2f;
    private static final float WHEEL_UNITS_PER_CLICK = 120f;
    // From about 60 m across (any studio with a far camera) down to a tabletop, in pixels per metre.
    private static final float MIN_ZOOM = 8f;
    private static final float MAX_ZOOM = 400f;

    private final Workspace workspace;
    private final Container panel = new Container(StudioStyle.CARD);
    private final Panel drawing = new Panel();
    private final Label hint;
    // Holds the Fit button while the user has zoomed.
    private final Container fitSlot = new Container();
    private boolean open;

    // Set by place(): the 3D view's edges in window pixels, y counting up.
    private Node gui;
    private float viewLeft;
    private float viewRight;
    private float viewBottom;
    private float viewTop;
    private float depth;
    // Where the panel was put, for covers(); y counts up, top is its upper edge.
    private float panelLeft;
    private float panelTop;
    private float panelWidth;
    private float panelHeight;

    // One picture per size, drawn into again on each redraw (AGENTS.md rule 3).
    private BufferedImage canvas;
    private int[] pixels;
    private ByteBuffer bytes;
    private Image image;

    private PlanDrawing.Plan plan;
    private PlanDrawing.View view;
    private long drawnState;
    private boolean redrawNeeded = true;
    // True once the user zoomed: the view then keeps its own scale and middle instead of fitting the scene.
    private boolean zoomed;
    private float sinceDrawn;

    private StudioLight draggedLight;
    private Prop draggedProp;
    // From the pointer to the dragged item's middle, in metres, so it does not jump when grabbed.
    private float offsetX;
    private float offsetZ;
    // Reused every frame and on every pointer move.
    private final Vector3f point = new Vector3f();
    private final Vector3f cameraPosition = new Vector3f();
    private final Vector3f cameraDirection = new Vector3f();

    StudioPlan(Workspace workspace) {
        this.workspace = workspace;
        Container header = panel.addChild(Widgets.row());
        header.addChild(new Label("Studio plan", StudioStyle.CARD_TITLE));
        header.addChild(fitSlot);
        Button export = header.addChild(Widgets.iconButton(Icon.DOWNLOAD));
        export.addClickCommands(source -> workspace.exportPlan());
        Button close = header.addChild(Widgets.iconButton(Icon.CLOSE));
        close.addClickCommands(source -> workspace.setPlanOpen(false));
        panel.addChild(drawing);
        hint = panel.addChild(new Label("Seen from above, the starting camera's side at the bottom. Drag a light "
                + "or object to move it; scroll to zoom.", StudioStyle.HINT));
        // Clicks on the panel stop there, so they never turn the camera behind it.
        MouseEventControl.addListenersToSpatial(panel, new DefaultMouseListener());
        // Lemur keeps sending moves and the release to the drawing while the button is held, even off the panel.
        CursorEventControl.addListenersToSpatial(drawing, new DefaultCursorListener() {
            @Override
            public void cursorButtonEvent(CursorButtonEvent event, Spatial target, Spatial capture) {
                event.setConsumed();
                if (event.getButtonIndex() != 0) {
                    return;
                }
                if (event.isPressed()) {
                    press(localX(event.getX()), localY(event.getY()));
                } else {
                    release();
                }
            }

            @Override
            public void cursorMoved(CursorMotionEvent event, Spatial target, Spatial capture) {
                if (isDragging()) {
                    event.setConsumed();
                    drag(localX(event.getX()), localY(event.getY()));
                } else if (event.getScrollDelta() != 0) {
                    event.setConsumed();
                    zoom(localX(event.getX()), localY(event.getY()), event.getScrollDelta());
                }
            }
        });
    }

    boolean isOpen() {
        return open;
    }

    void setOpen(boolean open) {
        this.open = open;
        if (!open) {
            release();
        }
        redrawNeeded = true;
        reposition();
    }

    /** True while a light or object is being dragged on the plan; undo and shortcuts wait for it. */
    boolean isDragging() {
        return draggedLight != null || draggedProp != null;
    }

    /** Whether the point (window pixels, y up) is on the open panel, where the wheel must not move the camera. */
    boolean covers(float x, float y) {
        return open && panel.getParent() != null && x >= panelLeft && x <= panelLeft + panelWidth
                && y <= panelTop && y >= panelTop - panelHeight;
    }

    /** The 3D view's edges in window pixels, y up; called by every layout. A null {@code gui} takes the panel away. */
    void place(Node gui, float left, float right, float bottom, float top, float depth) {
        this.gui = gui;
        this.viewLeft = left;
        this.viewRight = right;
        this.viewBottom = bottom;
        this.viewTop = top;
        this.depth = depth;
        reposition();
    }

    private void reposition() {
        if (!open || gui == null) {
            panel.removeFromParent();
            return;
        }
        float width = clamp((viewRight - viewLeft) * VIEW_SHARE, MIN_WIDTH, MAX_WIDTH);
        width = Math.min(width, viewRight - viewLeft - 2 * MARGIN);
        float inner = width - 2 * StudioStyle.CARD_PADDING;
        hint.setMaxWidth(inner);
        int drawingWidth = Math.max(1, Math.round(inner));
        int drawingHeight = Math.max(1, Math.round(inner * SHAPE));
        // A short window gets a shorter drawing rather than a panel running under the status bar.
        drawing.setPreferredSize(new Vector3f(drawingWidth, 1, 0));
        panel.setPreferredSize(null);
        float rest = panel.getPreferredSize().y - 1;
        drawingHeight = Math.max(1, Math.min(drawingHeight, Math.round(viewTop - viewBottom - 2 * MARGIN - rest)));
        drawing.setPreferredSize(new Vector3f(drawingWidth, drawingHeight, 0));
        makeCanvas(drawingWidth, drawingHeight);

        panelWidth = width;
        panelHeight = rest + drawingHeight;
        panel.setPreferredSize(new Vector3f(panelWidth, panelHeight, 0));
        // Whole pixels, so the drawing is copied to the screen one to one and stays sharp.
        panelLeft = Math.round(viewRight - MARGIN - panelWidth);
        panelTop = Math.round(viewTop - MARGIN);
        panel.setLocalTranslation(panelLeft, panelTop, depth);
        if (panel.getParent() == null) {
            gui.attachChild(panel);
        }
    }

    private void makeCanvas(int width, int height) {
        if (canvas != null && canvas.getWidth() == width && canvas.getHeight() == height) {
            return;
        }
        canvas = new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB);
        pixels = ((DataBufferInt) canvas.getRaster().getDataBuffer()).getData();
        bytes = BufferUtils.createByteBuffer(width * height * 4);
        image = new Image(Image.Format.RGBA8, width, height, bytes, ColorSpace.sRGB);
        Texture2D texture = new Texture2D(image);
        texture.setMinFilter(Texture.MinFilter.BilinearNoMipMaps);
        texture.setMagFilter(Texture.MagFilter.Bilinear);
        drawing.setBackground(new QuadBackgroundComponent(texture));
        redrawNeeded = true;
    }

    /** Engine thread, every frame: redraws only when something shown has changed. */
    void update(float tpf) {
        if (!open || canvas == null) {
            return;
        }
        sinceDrawn += tpf;
        if (sinceDrawn < REDRAW_GAP) {
            return;
        }
        long state = sceneState();
        if (state != drawnState || redrawNeeded) {
            redraw(state);
        }
    }

    private void redraw(long state) {
        drawnState = state;
        redrawNeeded = false;
        sinceDrawn = 0f;
        plan = capture(true);
        // Mid-drag the scale stays put, or the plan would slide under the pointer.
        if (view == null || !zoomed && !isDragging()) {
            view = PlanDrawing.fit(plan, 0, 0, canvas.getWidth(), canvas.getHeight());
        } else if (view.width() != canvas.getWidth() || view.height() != canvas.getHeight()) {
            // The panel changed size: same middle and scale in the new space.
            view = new PlanDrawing.View(0, 0, canvas.getWidth(), canvas.getHeight(), view.centreX(), view.centreZ(),
                    view.pixelsPerMetre());
        }
        Graphics2D g = canvas.createGraphics();
        PlanDrawing.draw(g, plan, view);
        g.dispose();
        upload();
    }

    // Around the pointer, so the spot under it stays put; wheel up (a positive change) zooms in.
    private void zoom(float x, float y, int wheel) {
        if (view == null) {
            return;
        }
        float scale = clamp(view.pixelsPerMetre() * (float) Math.pow(ZOOM_STEP, wheel / WHEEL_UNITS_PER_CLICK),
                MIN_ZOOM, MAX_ZOOM);
        float centreX = view.toMetresX(x) - (x - view.left() - view.width() / 2f) / scale;
        float centreZ = view.toMetresZ(y) - (y - view.top() - view.height() / 2f) / scale;
        view = new PlanDrawing.View(view.left(), view.top(), view.width(), view.height(), centreX, centreZ, scale);
        redrawNeeded = true;
        if (!zoomed) {
            zoomed = true;
            Button fit = fitSlot.addChild(Widgets.button(Icon.FOCUS, "Fit", StudioStyle.CHOICE));
            fit.addClickCommands(source -> fitScene());
            // The button may make the header taller.
            reposition();
        }
    }

    // Back to fitting the whole scene, as before the first zoom.
    private void fitScene() {
        zoomed = false;
        fitSlot.clearChildren();
        reposition();
        view = null;
        redrawNeeded = true;
    }

    // The engine's pictures start at the bottom row; Java's at the top.
    private void upload() {
        int width = canvas.getWidth();
        bytes.clear();
        for (int row = canvas.getHeight() - 1; row >= 0; row--) {
            int start = row * width;
            for (int column = 0; column < width; column++) {
                int argb = pixels[start + column];
                bytes.put((byte) (argb >> 16)).put((byte) (argb >> 8)).put((byte) argb).put((byte) (argb >>> 24));
            }
        }
        bytes.flip();
        image.setUpdateNeeded();
    }

    /** Everything the plan shows, as plain values safe to draw on another thread; exports leave out the selection. */
    PlanDrawing.Plan capture(boolean showSelection) {
        Object selected = showSelection ? workspace.selected() : null;
        List<StudioLight> lights = workspace.lights.getAll();
        List<PlanDrawing.LightMark> lightMarks = new ArrayList<>(lights.size());
        for (StudioLight light : lights) {
            workspace.lights.positionOf(light, point);
            lightMarks.add(new PlanDrawing.LightMark(light.getName(), light.getEquipment(), point.x, point.z,
                    light.getAngle(), light.getHeight(), light.getDistance(), light.getStops(), light.getKelvin(),
                    light.getSize(), light.getSurface(), light == selected));
        }
        List<Prop> props = workspace.props.getAll();
        List<PlanDrawing.PropMark> propMarks = new ArrayList<>(props.size());
        for (Prop prop : props) {
            propMarks.add(new PlanDrawing.PropMark(prop.getName(), prop.getX(), prop.getZ(), prop.getTurn(),
                    prop.getFootprintWidth(), prop.getFootprintDepth(), prop.getSize(), prop == selected));
        }
        StudioCamera camera = workspace.camera;
        camera.getPosition(cameraPosition);
        camera.getDirection(cameraDirection);
        float level = (float) Math.hypot(cameraDirection.x, cameraDirection.z);
        // Looking straight down there is no level direction; treat it as facing into the set.
        float headingX = level < 1e-4f ? 0f : cameraDirection.x / level;
        float headingZ = level < 1e-4f ? -1f : cameraDirection.z / level;
        PlanDrawing.CameraMark cameraMark = new PlanDrawing.CameraMark(cameraPosition.x, cameraPosition.z,
                cameraPosition.y, headingX, headingZ, camera.getHorizontalAngle(workspace.cropWidthShare()),
                camera.getFocalLength(), StudioCamera.apertureName(camera.getAperture()),
                workspace.aspect().getDisplayName());
        workspace.lights.getSubject(point);
        return new PlanDrawing.Plan(point.x, point.z, lightMarks, propMarks, cameraMark);
    }

    // A fingerprint of everything drawn; makes no new objects, as it runs every frame the panel is open.
    private long sceneState() {
        long state = 17;
        List<StudioLight> lights = workspace.lights.getAll();
        for (int i = 0; i < lights.size(); i++) {
            StudioLight light = lights.get(i);
            state = mix(state, System.identityHashCode(light));
            state = mix(state, light.getAngle());
            state = mix(state, light.getHeight());
            state = mix(state, light.getDistance());
            state = mix(state, light.getStops());
            state = mix(state, light.getKelvin());
            state = mix(state, light.getSize());
            state = mix(state, light.getSurface().ordinal());
        }
        List<Prop> props = workspace.props.getAll();
        for (int i = 0; i < props.size(); i++) {
            Prop prop = props.get(i);
            state = mix(state, System.identityHashCode(prop));
            state = mix(state, prop.getName().hashCode());
            state = mix(state, prop.getX());
            state = mix(state, prop.getZ());
            state = mix(state, prop.getTurn());
            state = mix(state, prop.getSize());
            state = mix(state, prop.getFootprintWidth());
            state = mix(state, prop.getFootprintDepth());
        }
        StudioCamera camera = workspace.camera;
        camera.getPosition(cameraPosition);
        camera.getDirection(cameraDirection);
        state = mix(state, cameraPosition.x);
        state = mix(state, cameraPosition.y);
        state = mix(state, cameraPosition.z);
        state = mix(state, cameraDirection.x);
        state = mix(state, cameraDirection.z);
        state = mix(state, camera.getHorizontalAngle(workspace.cropWidthShare()));
        state = mix(state, camera.getAperture());
        state = mix(state, System.identityHashCode(workspace.aspect()));
        return mix(state, System.identityHashCode(workspace.selected()));
    }

    private static long mix(long state, float value) {
        return mix(state, Float.floatToIntBits(value));
    }

    private static long mix(long state, int value) {
        return state * 1_000_003L + value;
    }

    private float localX(float windowX) {
        return windowX - drawing.getWorldTranslation().x;
    }

    // The drawing hangs down from its top edge; pictures count rows down from the top.
    private float localY(float windowY) {
        return drawing.getWorldTranslation().y - windowY;
    }

    private void press(float x, float y) {
        if (plan == null || view == null) {
            return;
        }
        // Lights first: they are drawn on top of objects.
        int lightIndex = PlanDrawing.lightAt(plan, view, x, y);
        List<StudioLight> lights = workspace.lights.getAll();
        if (lightIndex >= 0 && lightIndex < lights.size()) {
            StudioLight light = lights.get(lightIndex);
            workspace.select(light);
            if (light.isLocked()) {
                workspace.status("Locked: unlock it in the scene list to move it");
                return;
            }
            workspace.lights.positionOf(light, point);
            grab(point.x, point.z, x, y);
            draggedLight = light;
            return;
        }
        int propIndex = PlanDrawing.propAt(plan, view, x, y);
        List<Prop> props = workspace.props.getAll();
        if (propIndex >= 0 && propIndex < props.size()) {
            Prop prop = props.get(propIndex);
            workspace.select(prop);
            if (prop.isLocked()) {
                workspace.status("Locked: unlock it in the scene list to move it");
                return;
            }
            grab(prop.getX(), prop.getZ(), x, y);
            draggedProp = prop;
        }
    }

    private void grab(float itemX, float itemZ, float x, float y) {
        offsetX = itemX - view.toMetresX(x);
        offsetZ = itemZ - view.toMetresZ(y);
    }

    // Lights keep their height and face the subject; objects keep their height, turn and size.
    private void drag(float x, float y) {
        float metresX = view.toMetresX(x) + offsetX;
        float metresZ = view.toMetresZ(y) + offsetZ;
        if (draggedLight != null) {
            workspace.lights.placeAt(draggedLight, point.set(metresX, draggedLight.getHeight(), metresZ));
        } else if (draggedProp != null) {
            Prop prop = draggedProp;
            workspace.props.setPlacement(prop, metresX, prop.getY(), metresZ, prop.getTurn(), prop.getSize());
        }
        redrawNeeded = true;
    }

    private void release() {
        if (!isDragging()) {
            return;
        }
        Object moved = draggedLight != null ? draggedLight : draggedProp;
        draggedLight = null;
        draggedProp = null;
        // The sliders showed the old place during the drag; one undo step for the whole move.
        workspace.select(moved);
        workspace.noteActivity();
    }

    private static float clamp(float value, float min, float max) {
        return Math.max(min, Math.min(max, value));
    }
}
