package com.kitastudio.ui;

import com.jme3.math.ColorRGBA;
import com.kitastudio.lights.Equipment;
import com.kitastudio.lights.PhotoUnits;
import com.kitastudio.lights.ReflectorSurface;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.Shape;
import java.awt.Stroke;
import java.awt.geom.AffineTransform;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Line2D;
import java.awt.geom.Path2D;
import java.awt.geom.Rectangle2D;
import java.awt.geom.RoundRectangle2D;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** The studio seen from above, drawn with Java 2D: shared by the Plan panel and the exported plan picture. */
final class PlanDrawing {

    /** One light, in metres and degrees as the inspector shows them; {@code x}/{@code z} is where it stands. */
    record LightMark(String name, Equipment equipment, float x, float z, float angle, float height, float distance,
                     float stops, float kelvin, float size, ReflectorSurface surface, boolean selected) {
    }

    /** One object: its middle, turn in degrees and footprint in metres before turning. */
    record PropMark(String name, float x, float z, float turn, float width, float depth, float size,
                    boolean selected) {
    }

    /** {@code headingX}/{@code headingZ}: which way the lens points, level and of length 1. */
    record CameraMark(float x, float z, float height, float headingX, float headingZ, float angle,
                      float focalLength, String aperture, String crop) {
    }

    /** Lists keep the scene's order, so an index finds the light or object again. */
    record Plan(float subjectX, float subjectZ, List<LightMark> lights, List<PropMark> props, CameraMark camera) {
    }

    /** Where the plan sits in a picture: metres to pixels and back. Pixels count down from the top. */
    record View(float left, float top, float width, float height, float centreX, float centreZ,
                float pixelsPerMetre) {

        float toX(float metresX) {
            return left + width / 2f + (metresX - centreX) * pixelsPerMetre;
        }

        // Towards the starting camera is down the picture, as in a photographer's lighting diagram.
        float toY(float metresZ) {
            return top + height / 2f + (metresZ - centreZ) * pixelsPerMetre;
        }

        float toMetresX(float x) {
            return centreX + (x - left - width / 2f) / pixelsPerMetre;
        }

        float toMetresZ(float y) {
            return centreZ + (y - top - height / 2f) / pixelsPerMetre;
        }

        boolean contains(float x, float y) {
            return x >= left && x <= left + width && y >= top && y <= top + height;
        }
    }

    // The plan always shows at least this far round the subject, so a single close light is not huge.
    private static final float MIN_REACH = 3f;
    private static final float REACH_MARGIN = 0.6f;
    // A camera further than this many times the lights' reach is pinned to the edge, or the lights would be specks.
    private static final float CAMERA_REACH = 1.6f;
    // Room kept free for labels round the plan, in pixels.
    private static final float SIDE_ROOM = 72f;
    private static final float END_ROOM = 30f;
    /** How close a click must be to a light's middle to grab it, in pixels. */
    static final float LIGHT_HIT = 13f;
    private static final float MIN_PROP_HIT = 8f;
    // Grid square sizes in metres, finest first.
    private static final float[] GRID_STEPS = {0.1f, 0.25f, 0.5f, 1f, 2f, 5f, 10f};

    private static final Color PAPER = Color.WHITE;
    private static final Color PAPER_INK = new Color(0x141414);
    private static final Color PAPER_MUTED = new Color(0x7A7A7A);
    private static final Color GRID = new Color(0xEDEDED);
    private static final Color GUIDE = new Color(0xCFCFCF);
    private static final Color PROP_FILL = new Color(0xE4E4E4);
    private static final Color PROP_EDGE = new Color(0x9A9A9A);
    private static final Color LABEL_BACK = new Color(255, 255, 255, 215);
    private static final Color FRAME = new Color(0xE6E6E6);
    private static final Font NAME_FONT = LaunchStyle.medium(12f);
    private static final Font DETAIL_FONT = LaunchStyle.regular(11f);
    private static final Stroke HAIRLINE = new BasicStroke(1f);
    private static final Stroke OUTLINE = new BasicStroke(1.2f);
    private static final Stroke CHOSEN = new BasicStroke(2f);
    private static final Stroke DASHED = new BasicStroke(1f, BasicStroke.CAP_BUTT, BasicStroke.JOIN_MITER, 10f,
            new float[] {4f, 4f}, 0f);

    // Exported plan, in pixels before doubling for a sharp picture.
    private static final int PICTURE_WIDTH = 960;
    private static final int PICTURE_MIN_HEIGHT = 600;
    private static final int PICTURE_SCALE = 2;
    private static final float MAP_LEFT = 24f;
    private static final float MAP_TOP = 84f;
    private static final float MAP_WIDTH = 560f;
    private static final float LIST_LEFT = 612f;
    private static final float LIST_WIDTH = 324f;

    private PlanDrawing() {
    }

    /** Fits the lights and objects into the rectangle with room for labels; a far camera does not count. */
    static View fit(Plan plan, float left, float top, float width, float height) {
        float reach = MIN_REACH;
        for (LightMark light : plan.lights()) {
            reach = Math.max(reach, distance(light.x(), light.z(), plan.subjectX(), plan.subjectZ()));
        }
        for (PropMark prop : plan.props()) {
            float corner = 0.5f * (float) Math.hypot(prop.width(), prop.depth());
            reach = Math.max(reach, distance(prop.x(), prop.z(), plan.subjectX(), plan.subjectZ()) + corner);
        }
        CameraMark camera = plan.camera();
        float cameraDistance = distance(camera.x(), camera.z(), plan.subjectX(), plan.subjectZ());
        if (cameraDistance <= reach * CAMERA_REACH) {
            reach = Math.max(reach, cameraDistance);
        }
        reach += REACH_MARGIN;
        float room = Math.max(1f, Math.min(width - 2 * SIDE_ROOM, height - 2 * END_ROOM) / 2f);
        return new View(left, top, width, height, plan.subjectX(), plan.subjectZ(), room / reach);
    }

    /** The nearest light within {@link #LIGHT_HIT} pixels, or -1. */
    static int lightAt(Plan plan, View view, float x, float y) {
        int nearest = -1;
        float best = LIGHT_HIT;
        for (int i = 0; i < plan.lights().size(); i++) {
            LightMark light = plan.lights().get(i);
            float d = distance(view.toX(light.x()), view.toY(light.z()), x, y);
            if (d <= best) {
                best = d;
                nearest = i;
            }
        }
        return nearest;
    }

    /** The last-drawn (topmost) object whose footprint holds the point, or -1. Tiny objects stay clickable. */
    static int propAt(Plan plan, View view, float x, float y) {
        for (int i = plan.props().size() - 1; i >= 0; i--) {
            PropMark prop = plan.props().get(i);
            double turn = Math.toRadians(prop.turn());
            // Into the object's own axes: undo the turn drawn in footprint().
            double dx = x - view.toX(prop.x());
            double dy = y - view.toY(prop.z());
            double across = dx * Math.cos(turn) - dy * Math.sin(turn);
            double along = dx * Math.sin(turn) + dy * Math.cos(turn);
            float halfWidth = Math.max(MIN_PROP_HIT, prop.width() * view.pixelsPerMetre() / 2f);
            float halfDepth = Math.max(MIN_PROP_HIT, prop.depth() * view.pixelsPerMetre() / 2f);
            if (Math.abs(across) <= halfWidth && Math.abs(along) <= halfDepth) {
                return i;
            }
        }
        return -1;
    }

    /** Draws the plan into the view's rectangle and nothing outside it. */
    static void draw(Graphics2D g, Plan plan, View view) {
        Shape oldClip = g.getClip();
        g.clip(new Rectangle2D.Float(view.left(), view.top(), view.width(), view.height()));
        smooth(g);
        g.setColor(PAPER);
        g.fill(new Rectangle2D.Float(view.left(), view.top(), view.width(), view.height()));
        float step = gridStep(view.pixelsPerMetre());
        drawGrid(g, view, step);
        drawScale(g, view, step);
        List<Rectangle2D> labels = new ArrayList<>();
        for (PropMark prop : plan.props()) {
            drawProp(g, view, prop, labels);
        }
        drawSubject(g, view, plan);
        drawCamera(g, view, plan, labels);
        for (LightMark light : plan.lights()) {
            drawLightGuide(g, view, plan, light);
        }
        for (LightMark light : plan.lights()) {
            drawLight(g, view, plan, light);
        }
        for (LightMark light : plan.lights()) {
            drawLightLabel(g, view, plan, light, labels);
        }
        g.setClip(oldClip);
    }

    /** The exported plan: the diagram, then the equipment, camera and objects as a list beside it. */
    static BufferedImage picture(Plan plan, String title) {
        int height = Math.max(PICTURE_MIN_HEIGHT, Math.round(MAP_TOP + listHeight(plan) + 24f));
        BufferedImage picture = new BufferedImage(PICTURE_WIDTH * PICTURE_SCALE, height * PICTURE_SCALE,
                BufferedImage.TYPE_INT_RGB);
        Graphics2D g = picture.createGraphics();
        smooth(g);
        g.scale(PICTURE_SCALE, PICTURE_SCALE);
        g.setColor(PAPER);
        g.fillRect(0, 0, PICTURE_WIDTH, height);
        float mapHeight = height - MAP_TOP - 24f;
        View view = fit(plan, MAP_LEFT, MAP_TOP, MAP_WIDTH, mapHeight);
        g.setColor(PAPER_INK);
        g.setFont(LaunchStyle.medium(20f));
        g.drawString(title, MAP_LEFT, 44f);
        g.setColor(PAPER_MUTED);
        g.setFont(LaunchStyle.regular(12f));
        g.drawString("Studio plan, seen from above \u00B7 grid squares are "
                + metres(gridStep(view.pixelsPerMetre())) + " \u00B7 made with Kita Studio", MAP_LEFT, 64f);

        draw(g, plan, view);
        g.setColor(FRAME);
        g.setStroke(HAIRLINE);
        g.draw(new RoundRectangle2D.Float(MAP_LEFT, MAP_TOP, MAP_WIDTH, mapHeight, 12f, 12f));
        drawList(g, plan);
        g.dispose();
        return picture;
    }

    private static void smooth(Graphics2D g) {
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
        g.setRenderingHint(RenderingHints.KEY_FRACTIONALMETRICS, RenderingHints.VALUE_FRACTIONALMETRICS_ON);
    }

    // The finest grid with lines at least 14 pixels apart.
    private static float gridStep(float pixelsPerMetre) {
        for (float step : GRID_STEPS) {
            if (step * pixelsPerMetre >= 14f) {
                return step;
            }
        }
        return GRID_STEPS[GRID_STEPS.length - 1];
    }

    private static String metres(float value) {
        if (value == Math.round(value)) {
            return Math.round(value) + " m";
        }
        // 0.25 needs both decimals; 0.5 only one.
        boolean tenths = Math.abs(value * 10f - Math.round(value * 10f)) < 1e-4f;
        return String.format(Locale.ROOT, tenths ? "%.1f m" : "%.2f m", value);
    }

    private static void drawGrid(Graphics2D g, View view, float step) {
        g.setColor(GRID);
        g.setStroke(HAIRLINE);
        float firstX = (float) Math.floor(view.toMetresX(view.left()) / step) * step;
        for (float x = firstX; view.toX(x) <= view.left() + view.width(); x += step) {
            float px = view.toX(x);
            g.draw(new Line2D.Float(px, view.top(), px, view.top() + view.height()));
        }
        float firstZ = (float) Math.floor(view.toMetresZ(view.top()) / step) * step;
        for (float z = firstZ; view.toY(z) <= view.top() + view.height(); z += step) {
            float py = view.toY(z);
            g.draw(new Line2D.Float(view.left(), py, view.left() + view.width(), py));
        }
    }

    private static void drawScale(Graphics2D g, View view, float step) {
        float length = step * view.pixelsPerMetre();
        float x = view.left() + 12f;
        float y = view.top() + view.height() - 12f;
        g.setColor(PAPER_MUTED);
        g.setStroke(OUTLINE);
        g.draw(new Line2D.Float(x, y, x + length, y));
        g.draw(new Line2D.Float(x, y - 3f, x, y + 3f));
        g.draw(new Line2D.Float(x + length, y - 3f, x + length, y + 3f));
        g.setFont(DETAIL_FONT);
        g.drawString(metres(step), x + length + 6f, y + 4f);
    }

    private static void drawProp(Graphics2D g, View view, PropMark prop, List<Rectangle2D> labels) {
        Shape shape = footprint(view, prop);
        g.setColor(PROP_FILL);
        g.fill(shape);
        g.setColor(prop.selected() ? LaunchStyle.accent() : PROP_EDGE);
        g.setStroke(prop.selected() ? CHOSEN : OUTLINE);
        g.draw(shape);
        Rectangle2D bounds = shape.getBounds2D();
        g.setFont(DETAIL_FONT);
        FontMetrics metrics = g.getFontMetrics();
        float textX = (float) bounds.getCenterX() - metrics.stringWidth(prop.name()) / 2f;
        float textY = (float) bounds.getMaxY() + metrics.getAscent() + 3f;
        g.setColor(prop.selected() ? LaunchStyle.accent() : PAPER_MUTED);
        g.drawString(prop.name(), textX, textY);
        // Light labels keep off the name.
        labels.add(new Rectangle2D.Float(textX, textY - metrics.getAscent(), metrics.stringWidth(prop.name()),
                metrics.getHeight()));
    }

    // The engine turns objects anticlockwise seen from above; with y pointing down the picture that is a negative turn.
    private static Shape footprint(View view, PropMark prop) {
        float width = Math.max(4f, prop.width() * view.pixelsPerMetre());
        float depth = Math.max(4f, prop.depth() * view.pixelsPerMetre());
        AffineTransform place = new AffineTransform();
        place.translate(view.toX(prop.x()), view.toY(prop.z()));
        place.rotate(-Math.toRadians(prop.turn()));
        return place.createTransformedShape(new RoundRectangle2D.Float(-width / 2f, -depth / 2f, width, depth,
                6f, 6f));
    }

    private static void drawSubject(Graphics2D g, View view, Plan plan) {
        float x = view.toX(plan.subjectX());
        float y = view.toY(plan.subjectZ());
        g.setColor(PAPER_MUTED);
        g.setStroke(HAIRLINE);
        g.draw(new Line2D.Float(x - 5f, y, x + 5f, y));
        g.draw(new Line2D.Float(x, y - 5f, x, y + 5f));
    }

    private static void drawCamera(Graphics2D g, View view, Plan plan, List<Rectangle2D> labels) {
        CameraMark camera = plan.camera();
        float x = view.toX(camera.x());
        float y = view.toY(camera.z());
        float headingX = camera.headingX();
        float headingY = camera.headingZ();
        double half = Math.toRadians(camera.angle() / 2f);
        // Long enough to cross the whole plan from wherever the camera stands.
        float length = distance(x, y, view.left() + view.width() / 2f, view.top() + view.height() / 2f)
                + view.width() + view.height();
        g.setColor(GUIDE);
        g.setStroke(DASHED);
        for (int side = -1; side <= 1; side += 2) {
            double c = Math.cos(side * half);
            double s = Math.sin(side * half);
            float edgeX = (float) (headingX * c - headingY * s);
            float edgeY = (float) (headingX * s + headingY * c);
            g.draw(new Line2D.Float(x, y, x + edgeX * length, y + edgeY * length));
        }

        float inset = 18f;
        boolean pinned = x < view.left() + inset || x > view.left() + view.width() - inset
                || y < view.top() + inset || y > view.top() + view.height() - inset;
        if (pinned) {
            float[] edge = edgePoint(view, inset, view.toX(plan.subjectX()), view.toY(plan.subjectZ()), x, y);
            x = edge[0];
            y = edge[1];
        }
        AffineTransform old = g.getTransform();
        g.translate(x, y);
        g.rotate(Math.atan2(headingY, headingX));
        g.setColor(PAPER_INK);
        g.fill(new RoundRectangle2D.Float(-9f, -7f, 13f, 14f, 3f, 3f));
        Path2D lens = new Path2D.Float();
        lens.moveTo(4f, -3.5f);
        lens.lineTo(10f, -6f);
        lens.lineTo(10f, 6f);
        lens.lineTo(4f, 3.5f);
        lens.closePath();
        g.fill(lens);
        g.setTransform(old);

        float away = distance(camera.x(), camera.z(), plan.subjectX(), plan.subjectZ());
        String name = "Camera \u00B7 " + Math.round(camera.focalLength()) + " mm " + camera.aperture();
        String detail = String.format(Locale.ROOT, "%.1f m away \u00B7 %.1f m high", away, camera.height());
        placeLabel(g, view, name, detail, x, y, x - view.toX(plan.subjectX()), y - view.toY(plan.subjectZ()),
                false, labels);
    }

    // Where the line from the subject out to the camera leaves the plan, kept {@code inset} inside its edge.
    private static float[] edgePoint(View view, float inset, float fromX, float fromY, float toX, float toY) {
        float minX = view.left() + inset;
        float maxX = view.left() + view.width() - inset;
        float minY = view.top() + inset;
        float maxY = view.top() + view.height() - inset;
        float dx = toX - fromX;
        float dy = toY - fromY;
        float t = 1f;
        if (dx > 0) {
            t = Math.min(t, (maxX - fromX) / dx);
        } else if (dx < 0) {
            t = Math.min(t, (minX - fromX) / dx);
        }
        if (dy > 0) {
            t = Math.min(t, (maxY - fromY) / dy);
        } else if (dy < 0) {
            t = Math.min(t, (minY - fromY) / dy);
        }
        t = Math.max(0f, t);
        return new float[] {fromX + dx * t, fromY + dy * t};
    }

    private static void drawLightGuide(Graphics2D g, View view, Plan plan, LightMark light) {
        g.setColor(GUIDE);
        g.setStroke(DASHED);
        g.draw(new Line2D.Float(view.toX(light.x()), view.toY(light.z()), view.toX(plan.subjectX()),
                view.toY(plan.subjectZ())));
    }

    private static void drawLight(Graphics2D g, View view, Plan plan, LightMark light) {
        float x = view.toX(light.x());
        float y = view.toY(light.z());
        float towardsX = view.toX(plan.subjectX()) - x;
        float towardsY = view.toY(plan.subjectZ()) - y;
        float reach = (float) Math.hypot(towardsX, towardsY);
        double facing = reach < 0.001f ? -Math.PI / 2 : Math.atan2(towardsY, towardsX);
        Color glow = lightColour(light);

        AffineTransform old = g.getTransform();
        g.translate(x, y);
        g.rotate(facing);
        switch (light.equipment()) {
            case SOFTBOX -> {
                float width = Math.max(14f, light.size() * view.pixelsPerMetre());
                Path2D box = new Path2D.Float();
                box.moveTo(2f, -width / 2f);
                box.lineTo(2f, width / 2f);
                box.lineTo(-7f, width / 4f);
                box.lineTo(-7f, -width / 4f);
                box.closePath();
                g.setColor(PAPER_INK);
                g.fill(box);
                fillAndOutline(g, new Rectangle2D.Float(1f, -width / 2f, 4f, width), glow);
            }
            case SPOTLIGHT -> {
                double halfBeam = Math.toRadians(light.size() / 2f);
                float beam = Math.max(reach, 20f);
                Path2D cone = new Path2D.Float();
                cone.moveTo(6f, 0f);
                cone.lineTo(6f + beam * Math.cos(halfBeam), beam * Math.sin(halfBeam));
                cone.lineTo(6f + beam * Math.cos(halfBeam), -beam * Math.sin(halfBeam));
                cone.closePath();
                g.setColor(new Color(glow.getRed(), glow.getGreen(), glow.getBlue(), 60));
                g.fill(cone);
                g.setColor(PAPER_INK);
                g.fill(new RoundRectangle2D.Float(-8f, -5f, 12f, 10f, 3f, 3f));
                fillAndOutline(g, new Rectangle2D.Float(3f, -6f, 4f, 12f), glow);
            }
            case BARE_BULB -> {
                drawRays(g, 7f, 11f, 8);
                fillAndOutline(g, new Ellipse2D.Float(-6f, -6f, 12f, 12f), glow);
            }
            case SUN -> {
                drawRays(g, 9f, 14f, 12);
                fillAndOutline(g, new Ellipse2D.Float(-7.5f, -7.5f, 15f, 15f), glow);
                g.setColor(PAPER_INK);
                Path2D arrow = new Path2D.Float();
                arrow.moveTo(26f, 0f);
                arrow.lineTo(19f, -4f);
                arrow.lineTo(19f, 4f);
                arrow.closePath();
                g.draw(new Line2D.Float(16f, 0f, 22f, 0f));
                g.fill(arrow);
            }
            case REFLECTOR -> {
                float width = Math.max(12f, light.size() * view.pixelsPerMetre());
                fillAndOutline(g, new RoundRectangle2D.Float(-2f, -width / 2f, 4f, width, 4f, 4f), glow);
            }
        }
        g.setTransform(old);
        if (light.selected()) {
            g.setColor(LaunchStyle.accent());
            g.setStroke(CHOSEN);
            g.draw(new Ellipse2D.Float(x - LIGHT_HIT, y - LIGHT_HIT, 2 * LIGHT_HIT, 2 * LIGHT_HIT));
        }
    }

    private static void drawRays(Graphics2D g, float from, float to, int count) {
        g.setColor(PAPER_INK);
        g.setStroke(OUTLINE);
        for (int i = 0; i < count; i++) {
            double a = 2 * Math.PI * i / count;
            float c = (float) Math.cos(a);
            float s = (float) Math.sin(a);
            g.draw(new Line2D.Float(c * from, s * from, c * to, s * to));
        }
    }

    private static void fillAndOutline(Graphics2D g, Shape shape, Color fill) {
        g.setColor(fill);
        g.fill(shape);
        g.setColor(PAPER_INK);
        g.setStroke(OUTLINE);
        g.draw(shape);
    }

    private static Color lightColour(LightMark light) {
        ColorRGBA colour = new ColorRGBA();
        if (light.equipment().isReflector()) {
            light.surface().markerColour(colour);
        } else {
            PhotoUnits.kelvinToColor(light.kelvin(), colour);
        }
        return new Color(colour.r, colour.g, colour.b);
    }

    private static void drawLightLabel(Graphics2D g, View view, Plan plan, LightMark light,
                                       List<Rectangle2D> labels) {
        float x = view.toX(light.x());
        float y = view.toY(light.z());
        placeLabel(g, view, light.name(), placement(light), x, y, x - view.toX(plan.subjectX()),
                y - view.toY(plan.subjectZ()), light.selected(), labels);
    }

    // The sun's distance only sets its direction, so it is told by angle and how high it stands in the sky.
    private static String placement(LightMark light) {
        if (light.equipment() == Equipment.SUN) {
            return String.format(Locale.ROOT, "from %.0f\u00B0 \u00B7 %.0f\u00B0 up", light.angle(),
                    Math.toDegrees(Math.atan2(light.height(), light.distance())));
        }
        return String.format(Locale.ROOT, "%.1f m away \u00B7 %.1f m high \u00B7 %.0f\u00B0", light.distance(),
                light.height(), light.angle());
    }

    // Beside the symbol on the side away from the subject if there is room, else below, above or on the near side;
    // the first spot inside the plan that covers no earlier label wins. With no free spot (zoomed far out, or the item
    // at the edge) the label is left out, except the selected light's; zooming in brings it back.
    private static void placeLabel(Graphics2D g, View view, String name, String detail, float x, float y,
                                   float outX, float outY, boolean chosen, List<Rectangle2D> labels) {
        FontMetrics nameMetrics = g.getFontMetrics(NAME_FONT);
        FontMetrics detailMetrics = g.getFontMetrics(DETAIL_FONT);
        float width = Math.max(nameMetrics.stringWidth(name), detailMetrics.stringWidth(detail)) + 8f;
        float lineHeight = nameMetrics.getHeight();
        float height = lineHeight + detailMetrics.getHeight() + 4f;
        float gap = LIGHT_HIT + 4f;
        float outer = outX >= 0 ? x + gap : x - gap - width;
        float inner = outX >= 0 ? x - gap - width : x + gap;
        float below = y + gap;
        float above = y - gap - height;
        float[][] spots = {
            {outer, y - height / 2f},
            {x - width / 2f, outY >= 0 ? below : above},
            {x - width / 2f, outY >= 0 ? above : below},
            {inner, y - height / 2f}};
        Rectangle2D.Float box = null;
        for (float[] spot : spots) {
            Rectangle2D.Float candidate = new Rectangle2D.Float(spot[0], spot[1], width, height);
            boolean inside = candidate.x >= view.left() + 4f && candidate.y >= view.top() + 4f
                    && candidate.x + width <= view.left() + view.width() - 4f
                    && candidate.y + height <= view.top() + view.height() - 4f;
            if (inside && !overlaps(candidate, labels)) {
                box = candidate;
                break;
            }
        }
        if (box == null) {
            if (!chosen) {
                return;
            }
            box = new Rectangle2D.Float(clamp(outer, view.left() + 4f, view.left() + view.width() - 4f - width),
                    clamp(y - height / 2f, view.top() + 4f, view.top() + view.height() - 4f - height), width, height);
        }
        labels.add(box);

        g.setColor(LABEL_BACK);
        g.fill(new RoundRectangle2D.Float(box.x, box.y, box.width, box.height, 6f, 6f));
        g.setFont(NAME_FONT);
        g.setColor(chosen ? LaunchStyle.accent() : PAPER_INK);
        g.drawString(name, box.x + 4f, box.y + 2f + nameMetrics.getAscent());
        g.setFont(DETAIL_FONT);
        g.setColor(PAPER_MUTED);
        g.drawString(detail, box.x + 4f, box.y + 2f + lineHeight + detailMetrics.getAscent());
    }

    private static boolean overlaps(Rectangle2D box, List<Rectangle2D> labels) {
        for (Rectangle2D other : labels) {
            if (other.intersects(box)) {
                return true;
            }
        }
        return false;
    }

    private static float listHeight(Plan plan) {
        // Matches drawList: heading, three lines a light, the camera's heading and two lines, one line an object.
        return 42f + Math.max(1, plan.lights().size()) * 54f + 73f + 36f + Math.max(1, plan.props().size()) * 18f;
    }

    private static void drawList(Graphics2D g, Plan plan) {
        float y = MAP_TOP + 14f;
        y = heading(g, "Lights", y);
        if (plan.lights().isEmpty()) {
            y = line(g, "No lights", y) + 18f;
        }
        for (LightMark light : plan.lights()) {
            g.setColor(lightColour(light));
            Ellipse2D dot = new Ellipse2D.Float(LIST_LEFT, y - 9f, 10f, 10f);
            g.fill(dot);
            g.setColor(PAPER_INK);
            g.setStroke(HAIRLINE);
            g.draw(dot);
            g.setFont(NAME_FONT);
            g.drawString(light.name(), LIST_LEFT + 16f, y);
            g.setFont(DETAIL_FONT);
            g.setColor(PAPER_MUTED);
            String kind = equipmentLine(light);
            g.drawString(kind, LIST_LEFT + LIST_WIDTH - g.getFontMetrics().stringWidth(kind), y);
            y = line(g, settingsLine(light), y + 17f);
            y = line(g, placement(light), y + 15f) + 22f;
        }
        CameraMark camera = plan.camera();
        y = heading(g, "Camera", y + 8f);
        y = line(g, Math.round(camera.focalLength()) + " mm \u00B7 " + camera.aperture() + " \u00B7 " + camera.crop()
                + " crop", y);
        y = line(g, String.format(Locale.ROOT, "%.1f m from the subject \u00B7 %.1f m high \u00B7 %.0f\u00B0 wide",
                distance(camera.x(), camera.z(), plan.subjectX(), plan.subjectZ()), camera.height(),
                camera.angle()), y + 15f) + 22f;
        y = heading(g, "Objects", y + 8f);
        if (plan.props().isEmpty()) {
            line(g, "No objects", y);
        }
        for (PropMark prop : plan.props()) {
            y = line(g, prop.name() + " \u00B7 largest side " + metres(Math.round(prop.size() * 10f) / 10f),
                    y) + 18f;
        }
    }

    private static float heading(Graphics2D g, String text, float y) {
        g.setColor(PAPER_INK);
        g.setFont(LaunchStyle.medium(14f));
        g.drawString(text, LIST_LEFT, y);
        g.setColor(FRAME);
        g.setStroke(HAIRLINE);
        g.draw(new Line2D.Float(LIST_LEFT, y + 7f, LIST_LEFT + LIST_WIDTH, y + 7f));
        return y + 28f;
    }

    private static float line(Graphics2D g, String text, float y) {
        g.setColor(PAPER_MUTED);
        g.setFont(DETAIL_FONT);
        g.drawString(text, LIST_LEFT + 16f, y);
        return y;
    }

    private static String equipmentLine(LightMark light) {
        Equipment equipment = light.equipment();
        String kind = equipment.getDisplayName();
        if (equipment.isReflector()) {
            kind += " \u00B7 " + light.surface().getDisplayName();
        }
        if (equipment.hasSize()) {
            String size = String.format(Locale.ROOT, equipment.getSizeFormat(), light.size());
            kind += " \u00B7 " + (equipment == Equipment.SPOTLIGHT ? size + " beam" : size);
        }
        return kind;
    }

    private static String settingsLine(LightMark light) {
        if (light.equipment().isReflector()) {
            return "Bounces the lights that reach it";
        }
        return String.format(Locale.ROOT, "%+.1f stops \u00B7 %.0f K", light.stops(), light.kelvin());
    }

    private static float distance(float ax, float az, float bx, float bz) {
        return (float) Math.hypot(ax - bx, az - bz);
    }

    private static float clamp(float value, float min, float max) {
        return Math.max(min, Math.min(max, value));
    }
}
