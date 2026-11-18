package com.kitastudio.ui;

import com.kitastudio.camera.AspectRatio;
import com.kitastudio.camera.PostProcessing;
import com.kitastudio.camera.StudioCamera;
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
        lines.add(String.format(Locale.ROOT, "Exposure: %+.1f stops", post.getExposure()));
        lines.add(String.format(Locale.ROOT, "White balance: %.0f K", post.getWhiteBalance()));
        lines.add("Crop: " + aspect.getDisplayName());
        if (lights.isEmpty()) {
            lines.add("Lights: none");
        }
        for (StudioLight light : lights) {
            lines.add(String.format(Locale.ROOT, "%s: %s, %+.1f stops, %.0f K", light.getName(),
                    light.getEquipment().getDisplayName(), light.getStops(), light.getKelvin()));
        }
        return String.join("\n", lines);
    }
}
