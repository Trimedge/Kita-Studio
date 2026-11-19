package com.kitastudio.lights;

import com.jme3.math.ColorRGBA;
import com.jme3.math.FastMath;

/** The one place where photography units become engine values (AGENTS.md rule 2). */
public final class PhotoUnits {

    private PhotoUnits() {
    }

    /** One stop doubles the light: multiplier = 2^stops. */
    public static float stopsToMultiplier(float stops) {
        return FastMath.pow(2f, stops);
    }

    /** Tanner Helland's fit, about 1000-40000 K. */
    public static ColorRGBA kelvinToColor(float kelvin, ColorRGBA store) {
        float t = kelvin / 100f;
        float red;
        float green;
        float blue;

        if (t <= 66f) {
            red = 255f;
            green = 99.4708025861f * (float) Math.log(t) - 161.1195681661f;
        } else {
            red = 329.698727446f * FastMath.pow(t - 60f, -0.1332047592f);
            green = 288.1221695283f * FastMath.pow(t - 60f, -0.0755148492f);
        }

        if (t >= 66f) {
            blue = 255f;
        } else if (t <= 19f) {
            blue = 0f;
        } else {
            blue = 138.5177312231f * (float) Math.log(t - 10f) - 305.0447927307f;
        }

        return store.set(toUnit(red), toUnit(green), toUnit(blue), 1f);
    }

    // Clamps the curve fit's overshoot.
    private static float toUnit(float value) {
        return FastMath.clamp(value, 0f, 255f) / 255f;
    }
}
