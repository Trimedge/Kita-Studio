package com.kitastudio.camera;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;

import com.jme3.math.Quaternion;
import com.jme3.math.Vector3f;
import com.kitastudio.lights.Equipment;
import com.kitastudio.lights.LightSettings;
import com.kitastudio.lights.ReflectorSurface;
import java.util.List;
import org.junit.jupiter.api.Test;

class SavedViewsTest {

    private static SavedView view(String name) {
        return new SavedView(name, new Vector3f(1f, 2f, 3f), new Quaternion(), 85f, AspectRatio.SQUARE, null);
    }

    @Test
    void renamesInPlaceKeepingTheCamera() {
        SavedViews views = new SavedViews();
        views.add(view("View 1"));
        SavedView second = view("View 2");
        views.add(second);

        SavedView renamed = views.rename(second, "  Front  ");

        assertEquals("Front", renamed.getName());
        assertSame(renamed, views.getAll().get(1));
        assertSame(renamed, views.find("Front"));
        assertNull(views.find("View 2"));
        assertEquals(new Vector3f(1f, 2f, 3f), renamed.getPosition());
        assertEquals(85f, renamed.getFocalLength());
        assertSame(AspectRatio.SQUARE, renamed.getAspect());
    }

    @Test
    void keepsTheNameWhenBlankOrTaken() {
        SavedViews views = new SavedViews();
        SavedView first = view("Front");
        SavedView second = view("Side");
        views.add(first);
        views.add(second);

        assertSame(second, views.rename(second, "   "));
        assertSame(second, views.rename(second, "Front"));
        assertEquals(List.of(first, second), views.getAll());
    }

    @Test
    void mayKeepItsOwnName() {
        SavedViews views = new SavedViews();
        SavedView front = view("Front");
        views.add(front);

        assertEquals("Front", views.rename(front, "Front").getName());
    }

    @Test
    void shortensLongNames() {
        SavedViews views = new SavedViews();
        SavedView front = view("Front");
        views.add(front);

        String renamed = views.rename(front, "x".repeat(40)).getName();

        assertEquals(SavedViews.MAX_NAME_LENGTH, renamed.length());
    }

    @Test
    void ignoresViewsNoLongerSaved() {
        SavedViews views = new SavedViews();
        SavedView kept = view("Front");
        SavedView gone = view("Side");
        views.add(kept);

        assertSame(gone, views.rename(gone, "Back"));
        assertEquals(List.of(kept), views.getAll());
    }

    @Test
    void keepsOwnLightsWhenRenamedAndCanDropThem() {
        SavedViews views = new SavedViews();
        views.add(view("Front"));
        LightSettings softbox = new LightSettings(Equipment.SOFTBOX, true, -45f, 3.5f, 4f, 1f, 3200f, 1f,
                ReflectorSurface.WHITE, false);

        SavedView own = views.setLights(views.getAll().get(0), List.of(softbox));
        assertEquals(List.of(softbox), own.getLights());
        assertSame(own, views.getAll().get(0));

        SavedView renamed = views.rename(own, "Side");
        assertEquals(List.of(softbox), renamed.getLights());

        assertNull(views.setLights(renamed, null).getLights());
    }
}
