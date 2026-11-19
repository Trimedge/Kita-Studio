package com.kitastudio.ui;

import com.jme3.math.Vector3f;
import com.jme3.scene.Node;
import com.kitastudio.io.SceneData;
import com.kitastudio.io.SettingsStore;
import com.simsilica.lemur.Button;
import com.simsilica.lemur.Container;
import com.simsilica.lemur.Insets3f;
import com.simsilica.lemur.Label;
import com.simsilica.lemur.event.DefaultMouseListener;
import com.simsilica.lemur.event.MouseEventControl;
import java.util.EnumSet;
import java.util.Set;

/** The first-run checklist in the corner of the 3D view; each step ticks itself off when the user does it. */
final class GettingStarted {

    /** Set once the user closes the checklist or finishes it. */
    static final String DONE_SETTING = "KitaGettingStartedDone";
    private static final float WIDTH = 290f;
    private static final float MARGIN = 12f;

    enum Step {
        MODEL("Place a model", "Library, Objects: add one, or drag the bust to a new spot"),
        LIGHT("Move a light", "Drag the softbox's glowing marker; light from the side shows a face's shape"),
        LENS("Set the lens or crop", "Camera tab: 85 mm flatters portraits; the crop button picks the shape"),
        EXPORT("Export the picture", "Export, top right (Ctrl+E), saves it as a PNG or JPG");

        private final String title;
        private final String tip;

        Step(String title, String tip) {
            this.title = title;
            this.tip = tip;
        }
    }

    private final Workspace workspace;
    private final Container panel = new Container(StudioStyle.CARD);
    private final Set<Step> done = EnumSet.noneOf(Step.class);
    // The scene as it was opened; a step counts once the scene differs from it in that step's way.
    private SceneData baseline;
    private boolean shown;
    // Where the last layout put the view's corner; ticks re-place the card without a full layout.
    private Node gui;
    private float left;
    private float bottom;
    private float depth;

    GettingStarted(Workspace workspace) {
        this.workspace = workspace;
        // Clicks on the card stop there, so they never turn the camera behind it.
        MouseEventControl.addListenersToSpatial(panel, new DefaultMouseListener());
        shown = !workspace.settings().getBoolean(DONE_SETTING);
        rebuild();
    }

    /** Help menu: shows it again, even after it was closed for good. */
    void open() {
        shown = true;
        rebuild();
        reposition();
    }

    /** Call when a scene is opened or started; ticks already earned stay. */
    void setBaseline(SceneData scene) {
        baseline = scene;
    }

    /** Called with each undo step, so every way of changing the scene is seen without per-frame checks. */
    void check(SceneData scene) {
        if (!shown || baseline == null) {
            return;
        }
        boolean changed = false;
        if (!done.contains(Step.MODEL) && objectsDiffer(baseline, scene)) {
            changed |= done.add(Step.MODEL);
        }
        if (!done.contains(Step.LIGHT) && lightsDiffer(baseline, scene)) {
            changed |= done.add(Step.LIGHT);
        }
        if (!done.contains(Step.LENS) && lensDiffers(baseline, scene)) {
            changed |= done.add(Step.LENS);
        }
        if (changed) {
            stepsChanged();
        }
    }

    void exported() {
        if (shown && done.add(Step.EXPORT)) {
            stepsChanged();
        }
    }

    private void stepsChanged() {
        if (done.size() == Step.values().length) {
            remember();
        }
        rebuild();
        reposition();
    }

    private void close() {
        shown = false;
        remember();
        panel.removeFromParent();
        workspace.status("Getting started is in the menu at the top right");
    }

    private void remember() {
        workspace.settings().putBoolean(DONE_SETTING, true);
        SettingsStore.save(workspace.settings());
    }

    private void rebuild() {
        panel.clearChildren();
        Container header = panel.addChild(Widgets.row());
        boolean finished = done.size() == Step.values().length;
        header.addChild(new Label(finished ? "Your first picture is made"
                : "Getting started  \u00B7  " + done.size() + " of " + Step.values().length, StudioStyle.CARD_TITLE));
        Button closeButton = header.addChild(Widgets.iconButton(Icon.CLOSE));
        closeButton.addClickCommands(source -> close());

        boolean tipShown = false;
        for (Step step : Step.values()) {
            boolean ticked = done.contains(step);
            Label row = panel.addChild(ticked ? new Label(step.title, StudioStyle.HINT) : new Label(step.title));
            row.setIcon(Icons.component(ticked ? Icon.CHECK : Icon.SQUARE,
                    ticked ? StudioStyle.ACCENT : StudioStyle.MUTED));
            row.setInsets(new Insets3f(4, 0, 0, 0));
            // Only the next step's tip, so the card stays small over the picture.
            if (!ticked && !tipShown) {
                tipShown = true;
                Label tip = panel.addChild(new Label(step.tip, StudioStyle.HINT));
                tip.setMaxWidth(WIDTH - 2 * StudioStyle.CARD_PADDING);
                tip.setInsets(new Insets3f(0, 22, 2, 0));
            }
        }
        if (finished) {
            Widgets.hint(panel, "Try a lighting setup or an effect next. Help has this list again.");
        }
    }

    /** Bottom-left corner of the 3D view, in window pixels; called by every layout. */
    void place(Node gui, float left, float bottom, float depth) {
        this.gui = gui;
        this.left = left;
        this.bottom = bottom;
        this.depth = depth;
        reposition();
    }

    private void reposition() {
        if (!shown || gui == null) {
            panel.removeFromParent();
            return;
        }
        // Cleared first, or Lemur would keep reporting the height from before the last rebuild.
        panel.setPreferredSize(null);
        float height = panel.getPreferredSize().y;
        panel.setPreferredSize(new Vector3f(WIDTH, height, 0));
        panel.setLocalTranslation(left + MARGIN, bottom + MARGIN + height, depth);
        if (panel.getParent() == null) {
            gui.attachChild(panel);
        }
    }

    private static boolean objectsDiffer(SceneData a, SceneData b) {
        if (a.objects.size() != b.objects.size()) {
            return true;
        }
        for (int i = 0; i < a.objects.size(); i++) {
            SceneData.Item x = a.objects.get(i);
            SceneData.Item y = b.objects.get(i);
            if (x.x != y.x || x.y != y.y || x.z != y.z || x.turn != y.turn || x.size != y.size) {
                return true;
            }
        }
        return false;
    }

    private static boolean lightsDiffer(SceneData a, SceneData b) {
        if (a.lights.size() != b.lights.size()) {
            return true;
        }
        for (int i = 0; i < a.lights.size(); i++) {
            SceneData.LightItem x = a.lights.get(i);
            SceneData.LightItem y = b.lights.get(i);
            if (x.angle != y.angle || x.height != y.height || x.distance != y.distance || x.stops != y.stops
                    || x.kelvin != y.kelvin || x.size != y.size) {
                return true;
            }
        }
        return false;
    }

    private static boolean lensDiffers(SceneData a, SceneData b) {
        return a.focalLength != b.focalLength || a.aperture != b.aperture || a.focusDistance != b.focusDistance
                || !a.aspect.equals(b.aspect) || a.aspectWidth != b.aspectWidth || a.aspectHeight != b.aspectHeight;
    }
}
