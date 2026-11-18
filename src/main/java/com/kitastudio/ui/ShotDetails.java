package com.kitastudio.ui;

import com.kitastudio.camera.AspectRatio;
import com.kitastudio.camera.PostProcessing;
import com.kitastudio.camera.StudioCamera;
import com.kitastudio.camera.ToneControl;
import com.kitastudio.lights.StudioLight;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** The shot's settings in plain text (lens, exposure, crop, lights), stored inside exported pictures. */
final class ShotDetails {

    private ShotDetails() {
    }

    static String describe(StudioCamera camera, PostProcessing post, List<StudioLight> lights, AspectRatio aspect) {
        List<String> lines = new ArrayList<>();
        // Locale.ROOT: always a dot as the decimal mark, whatever the computer's language.
        lines.add(String.format(Locale.ROOT, "Focal length: %.0f mm", camera.getFocalLength()));
        lines.add(String.format(Locale.ROOT, "Aperture: %s, focused at %.1f m",
                StudioCamera.apertureName(camera.getAperture()), camera.getFocusDistance()));
        lines.add(String.format(Locale.ROOT, "Exposure: %+.1f stops", post.getExposure()));
        lines.add(String.format(Locale.ROOT, "White balance: %.0f K", post.getWhiteBalance()));
        // Only the tone sliders that were moved, so an untouched shot stays short.
        for (ToneControl control : ToneControl.values()) {
            if (post.getTone(control) != 0f) {
                lines.add(String.format(Locale.ROOT, "%s: %+.0f", control.getDisplayName(), post.getTone(control)));
            }
        }
        lines.add("Crop: " + aspect.getDisplayName());
        if (lights.isEmpty()) {
            lines.add("Lights: none");
        }
        for (StudioLight light : lights) {
            if (light.getEquipment().isReflector()) {
                // A reflector has no power or colour of its own; its surface sets what it bounces.
                lines.add(String.format(Locale.ROOT, "%s: %s, %s", light.getName(),
                        light.getEquipment().getDisplayName(),
                        light.getSurface().getDisplayName().toLowerCase(Locale.ROOT)));
            } else {
                lines.add(String.format(Locale.ROOT, "%s: %s, %+.1f stops, %.0f K", light.getName(),
                        light.getEquipment().getDisplayName(), light.getStops(), light.getKelvin()));
            }
        }
        return String.join("\n", lines);
    }
}
