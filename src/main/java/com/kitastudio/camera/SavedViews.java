package com.kitastudio.camera;

import com.kitastudio.lights.LightSettings;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** The scene's saved views, in the order they were saved. */
public final class SavedViews {

    public static final int MAX_NAME_LENGTH = 30;

    private final List<SavedView> views = new ArrayList<>();

    public List<SavedView> getAll() {
        return Collections.unmodifiableList(views);
    }

    /** A blank name gets the next free "View N". */
    public SavedView save(String name, StudioCamera camera, AspectRatio aspect) {
        SavedView view = new SavedView(cleanName(name), camera.getPosition(), camera.getRotation(),
                camera.getFocalLength(), aspect, null);
        views.add(view);
        return view;
    }

    public void add(SavedView view) {
        views.add(view);
    }

    public void remove(SavedView view) {
        views.remove(view);
    }

    /** Keeps name and place; returns the updated view, or {@code view} unchanged if it is no longer saved. */
    public SavedView update(SavedView view, StudioCamera camera, AspectRatio aspect) {
        int index = views.indexOf(view);
        if (index < 0) {
            return view;
        }
        SavedView updated = new SavedView(view.getName(), camera.getPosition(), camera.getRotation(),
                camera.getFocalLength(), aspect, view.getLights());
        views.set(index, updated);
        return updated;
    }

    /** Returns {@code view} unchanged if the name is blank or taken, or the view is no longer saved. */
    public SavedView rename(SavedView view, String name) {
        int index = views.indexOf(view);
        String clean = limit(name);
        SavedView holder = find(clean);
        if (index < 0 || clean.isEmpty() || (holder != null && holder != view)) {
            return view;
        }
        SavedView renamed = new SavedView(clean, view.getPosition(), view.getRotation(), view.getFocalLength(),
                view.getAspect(), view.getLights());
        views.set(index, renamed);
        return renamed;
    }

    /** Null lights: the view uses the shared lights. Returns {@code view} unchanged if it is no longer saved. */
    public SavedView setLights(SavedView view, List<LightSettings> lights) {
        int index = views.indexOf(view);
        if (index < 0) {
            return view;
        }
        SavedView changed = new SavedView(view.getName(), view.getPosition(), view.getRotation(),
                view.getFocalLength(), view.getAspect(), lights);
        views.set(index, changed);
        return changed;
    }

    public SavedView find(String name) {
        for (SavedView view : views) {
            if (view.getName().equals(name)) {
                return view;
            }
        }
        return null;
    }

    public void clear() {
        views.clear();
    }

    /** The crop shape is set by the caller. */
    public void moveCamera(SavedView view, StudioCamera camera) {
        camera.setPose(view.getPosition(), view.getRotation());
        camera.setFocalLength(view.getFocalLength());
    }

    /** "View 1", "View 2" and so on, never repeated. */
    public String nextName() {
        int number = views.size() + 1;
        while (hasName("View " + number)) {
            number++;
        }
        return "View " + number;
    }

    private String cleanName(String name) {
        String clean = limit(name);
        return clean.isEmpty() ? nextName() : clean;
    }

    private static String limit(String name) {
        String clean = name == null ? "" : name.strip();
        return clean.length() > MAX_NAME_LENGTH ? clean.substring(0, MAX_NAME_LENGTH) : clean;
    }

    private boolean hasName(String name) {
        for (SavedView view : views) {
            if (view.getName().equals(name)) {
                return true;
            }
        }
        return false;
    }
}
