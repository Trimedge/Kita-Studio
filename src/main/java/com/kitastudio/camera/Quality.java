package com.kitastudio.camera;

import com.jme3.system.AppSettings;

/** Live preview quality against GPU cost (AGENTS.md rule 5); exports always use High. */
public enum Quality {
    LOW("Low", 1024, false, false, 12),
    MEDIUM("Medium", 2048, true, true, 24),
    HIGH("High", 4096, true, true, 48);

    private static final String SETTINGS_KEY = "KitaQuality";

    private final String displayName;
    private final int shadowMapSize;
    private final boolean smoothShadowEdges;
    private final boolean antiAliasing;
    private final int blurSamples;

    Quality(String displayName, int shadowMapSize, boolean smoothShadowEdges, boolean antiAliasing,
            int blurSamples) {
        this.displayName = displayName;
        this.shadowMapSize = shadowMapSize;
        this.smoothShadowEdges = smoothShadowEdges;
        this.antiAliasing = antiAliasing;
        this.blurSamples = blurSamples;
    }

    public String getDisplayName() {
        return displayName;
    }

    /** Pixels per side of each shadow map. */
    public int getShadowMapSize() {
        return shadowMapSize;
    }

    public boolean hasSmoothShadowEdges() {
        return smoothShadowEdges;
    }

    /** FXAA on the finished picture. */
    public boolean hasAntiAliasing() {
        return antiAliasing;
    }

    public int getBlurSamples() {
        return blurSamples;
    }

    /** Medium if none was stored yet. */
    public static Quality readFrom(AppSettings settings) {
        String stored = settings.getString(SETTINGS_KEY);
        for (Quality quality : values()) {
            if (quality.name().equals(stored)) {
                return quality;
            }
        }
        return MEDIUM;
    }

    /** Shared by the launch window and the studio. */
    public void writeTo(AppSettings settings) {
        settings.putString(SETTINGS_KEY, name());
    }
}
