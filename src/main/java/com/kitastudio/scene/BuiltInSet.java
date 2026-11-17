package com.kitastudio.scene;

/** Ready-made 3D sets to shoot in, built from simple boxes (see {@link StageSet}). */
public enum BuiltInSet {
    ROOM_CORNER("Room corner", "Wooden floor and two pale walls"),
    TABLETOP("Tabletop", "A wooden table against a wall; objects stand on the table");

    private final String displayName;
    private final String description;

    BuiltInSet(String displayName, String description) {
        this.displayName = displayName;
        this.description = description;
    }

    public String getDisplayName() {
        return displayName;
    }

    public String getDescription() {
        return description;
    }
}
