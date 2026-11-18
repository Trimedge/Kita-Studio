package com.kitastudio.ui;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.jme3.math.Ray;
import com.jme3.math.Vector3f;
import org.junit.jupiter.api.Test;

class MoveGizmoTest {

    private static Ray rayTowards(Vector3f from, Vector3f to) {
        return new Ray(from, to.subtract(from).normalizeLocal());
    }

    @Test
    void findsWhereThePointerMeetsTheAxis() {
        Vector3f middle = new Vector3f(0, 1, 0);
        // Looking from the front at a point 2 m to the right of the middle: 2 m along X.
        assertEquals(2f, MoveGizmo.along(MoveGizmo.X, middle, rayTowards(new Vector3f(0, 1, 5),
                new Vector3f(2, 1, 0)), new Vector3f()), 1e-4f);
        // Looking from the front at a point 0.5 m above the middle: 0.5 m along Y.
        assertEquals(0.5f, MoveGizmo.along(MoveGizmo.Y, middle, rayTowards(new Vector3f(0, 1, 5),
                new Vector3f(0, 1.5f, 0)), new Vector3f()), 1e-4f);
    }

    @Test
    void refusesAnAxisPointingAlongTheLineOfSight() {
        // Looking straight down the Z axis: any point on it is under the pointer, so there is no answer.
        float along = MoveGizmo.along(MoveGizmo.Z, new Vector3f(), rayTowards(new Vector3f(0, 0, 5),
                new Vector3f()), new Vector3f());
        assertTrue(Float.isNaN(along));
    }
}
