package com.kitastudio.camera;

import com.jme3.system.AppSettings;

/**
 * How good the live preview looks, against how hard the graphics chip has to work (AGENTS.md rule 5).
 * Low suits laptops with built-in graphics; High suits gaming PCs. Exports always use High.
 */
public enum Quality {
    LOW("Low", 1024, false, false),
    MEDIUM("Medium", 2048, true, true),
    HIGH("High", 4096, true, true);

    // The name under which the choice is stored with the other window settings.
    private static final String SETTINGS_KEY = "KitaQuality";

    private final String displayName;
    private final int shadowMapSize;
    private final boolean smoothShadowEdges;
    private final boolean antiAliasing;

    Quality(String displayName, int shadowMapSize, boolean smoothShadowEdges, boolean antiAliasing) {
        this.displayName = displayName;
        this.shadowMapSize = shadowMapSize;
        this.smoothShadowEdges = smoothShadowEdges;
        this.antiAliasing = antiAliasing;
    }

    public String getDisplayName() {
        return displayName;
    }

    /** Pixels per side of each shadow picture: bigger gives sharper shadows but costs more. */
    public int getShadowMapSize() {
        return shadowMapSize;
    }

    /** Whether shadow edges are blended from several samples instead of one, which hides jagged steps. */
    public boolean hasSmoothShadowEdges() {
        return smoothShadowEdges;
    }

    /** Whether the edges of objects are smoothed (FXAA, a cheap anti-aliasing done on the finished picture). */
    public boolean hasAntiAliasing() {
        return antiAliasing;
    }

    /** The quality stored in the settings, or Medium if none was stored yet. */
    public static Quality readFrom(AppSettings settings) {
        String stored = settings.getString(SETTINGS_KEY);
        for (Quality quality : values()) {
            if (quality.name().equals(stored)) {
                return quality;
            }
        }
        return MEDIUM;
    }

    /** Stores this quality with the other settings, so the launch window and the studio share it. */
    public void writeTo(AppSettings settings) {
        settings.putString(SETTINGS_KEY, name());
    }
}
