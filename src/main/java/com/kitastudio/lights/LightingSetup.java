package com.kitastudio.lights;

/**
 * Classic portrait lighting setups, one click each. Every setup is a list of lights placed the way a
 * photographer would describe it: angle around the subject, height, distance, and power in stops.
 * Angles: 0 is beside the camera, negative is camera-left, 180 is behind the subject.
 */
public enum LightingSetup {
    THREE_POINT("Three-point", "Key, fill and rim: the all-round standard",
            new Placement(Equipment.SOFTBOX, -45f, 3f, 3.5f, 0f, true),
            // Two stops under the key and no shadows of its own, so it only lifts the dark side.
            new Placement(Equipment.SOFTBOX, 50f, 1.6f, 3.5f, -2f, false),
            new Placement(Equipment.SPOTLIGHT, 150f, 3f, 3.5f, -0.5f, false)),

    REMBRANDT("Rembrandt", "High side light; a small triangle of light on the far cheek",
            new Placement(Equipment.SOFTBOX, -50f, 3.2f, 3f, 0f, true),
            new Placement(Equipment.SOFTBOX, 60f, 1.4f, 3.5f, -2.5f, false)),

    BUTTERFLY("Butterfly", "Light straight in front and high, with a reflector below the chin",
            new Placement(Equipment.SOFTBOX, 0f, 3.6f, 2.5f, 0f, true),
            // The "reflector": a weak light low in front that softens shadows under the chin.
            new Placement(Equipment.SOFTBOX, 0f, 0.5f, 2.5f, -2f, false)),

    SPLIT("Split", "Light from one side only: half the face lit, half in shadow",
            new Placement(Equipment.SOFTBOX, -90f, 1.8f, 3f, 0f, true)),

    LOOP("Loop", "Slightly to the side and above; a small loop of shadow from the nose",
            new Placement(Equipment.SOFTBOX, -30f, 2.6f, 3f, 0f, true),
            new Placement(Equipment.SOFTBOX, 45f, 1.6f, 3.5f, -2f, false));

    private final String displayName;
    private final String description;
    private final Placement[] placements;

    LightingSetup(String displayName, String description, Placement... placements) {
        this.displayName = displayName;
        this.description = description;
        this.placements = placements;
    }

    public String getDisplayName() {
        return displayName;
    }

    /** One line explaining what the setup looks like. */
    public String getDescription() {
        return description;
    }

    Placement[] getPlacements() {
        return placements;
    }

    /** One light in a setup. */
    record Placement(Equipment equipment, float angle, float height, float distance,
                     float stops, boolean castsShadows) {
    }
}
