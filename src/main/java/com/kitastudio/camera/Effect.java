package com.kitastudio.camera;

import java.util.List;

/**
 * Picture effects the user can stack as layers (see {@link EffectLayer}), grouped and in the order the menu lists
 * them. Scenes save the constant's name, so names never change; the order can.
 */
public enum Effect {
    AMBIENT_OCCLUSION(Group.LIGHT, "Contact shadows", "Darkens creases and where things touch", -1, false,
            new EffectSetting("Radius", "%.1f m", 0.1f, 3f, 0.6f, 0.1f)),
    HAZE(Group.LIGHT, "Haze", "Distant things fade into a light mist", -1, false,
            new EffectSetting("Distance", "%.0f m", 5f, 200f, 30f, 5f)),
    BLOOM(Group.LIGHT, "Bloom", "Bright areas glow softly", -1, false,
            new EffectSetting("Spread", "%.1f", 0.5f, 4f, 1.5f, 0.1f)),
    // Driven by the studio lights, not the picture: see LensFlareFilter.
    LENS_FLARE(Group.LENS, "Lens flare", "Glints and ghosts from lights shining into the lens", -1, false,
            new EffectSetting("Ghosts", "%.0f%%", 0f, 200f, 100f, 10f),
            new EffectSetting("Streak", "%.0f%%", 0f, 300f, 100f, 10f)),
    // Shown as "Colour fringe" before it got its optical name.
    CHROMATIC(Group.LENS, "Chromatic aberration", "Red and blue fringes towards the edges, as from a real lens",
            6, true,
            new EffectSetting("Edges only", "%.0f%%", 0f, 100f, 0f, 5f)),
    ZOOM_BLUR(Group.LENS, "Zoom blur", "Streaks out from the centre", -1, false,
            new EffectSetting("Length", "%.1f", 0.2f, 3f, 1f, 0.1f)),
    VIGNETTE(Group.LENS, "Vignette", "Darker corners draw the eye inwards", 3, true,
            new EffectSetting("Clear middle", "%.0f%%", 0f, 90f, 35f, 5f)),
    FILM_GRAIN(Group.LENS, "Film grain", "Fine random speckle, like film", 2, true,
            new EffectSetting("Grain size", "%.0f px", 1f, 4f, 1f, 1f)),
    BLACK_AND_WHITE(Group.COLOUR, "Black & white", "Removes the colour", 4, false,
            // Like the coloured filters black-and-white photographers use: + red brightens skin and darkens
            // blue skies, - blue does the opposite.
            new EffectSetting("Red or blue filter", "%+.0f", -100f, 100f, 0f, 10f)),
    SEPIA(Group.COLOUR, "Sepia", "The warm brown of old photographs", 5, false,
            new EffectSetting("Fade", "%.0f%%", 0f, 100f, 0f, 5f)),
    OUTLINE(Group.DRAWING, "Ink outline", "Dark cartoon edges around shapes", -1, false,
            new EffectSetting("Darkness", "%.0f%%", 0f, 100f, 100f, 5f)),
    CROSS_HATCH(Group.DRAWING, "Cross-hatch", "A pen drawing made of crossing lines", -1, false,
            new EffectSetting("Line thickness", "%.1f", 0.5f, 4f, 1f, 0.1f)),
    POSTERIZE(Group.DRAWING, "Posterize", "Fewer, flatter colours, like a print", -1, false,
            new EffectSetting("Gamma", "%.2f", 0.3f, 1.2f, 0.6f, 0.05f)),
    DITHER(Group.RETRO, "Dither", "Few colours and a retro dot pattern", 1, true,
            new EffectSetting("Dot size", "%.0f px", 1f, 4f, 1f, 1f)),
    HALFTONE(Group.RETRO, "Halftone", "Printed newspaper dots", 8, true,
            new EffectSetting("Angle", "%.0f\u00B0", 0f, 90f, 0f, 5f)),
    PIXELATE(Group.RETRO, "Pixelate", "Big square pixels", 7, true),
    SCANLINES(Group.RETRO, "Scanlines", "The lines of an old TV screen", 9, true,
            new EffectSetting("Line spacing", "%.0f px", 2f, 8f, 2f, 1f));

    /** The headings the effect menu sorts effects under, in menu order. */
    public enum Group {
        LIGHT("Light"),
        LENS("Lens and film"),
        COLOUR("Colour"),
        DRAWING("Drawing"),
        RETRO("Retro and print");

        private final String displayName;

        Group(String displayName) {
            this.displayName = displayName;
        }

        public String getDisplayName() {
            return displayName;
        }
    }

    private final Group group;
    private final List<EffectSetting> settings;
    private final String displayName;
    private final String description;
    private final int shaderMode;
    private final boolean finishing;

    Effect(Group group, String displayName, String description, int shaderMode, boolean finishing,
           EffectSetting... settings) {
        this.group = group;
        this.settings = List.of(settings);
        this.displayName = displayName;
        this.description = description;
        this.shaderMode = shaderMode;
        this.finishing = finishing;
    }

    public Group getGroup() {
        return group;
    }

    /** The controls besides Strength; each starts at the value the effect had before it had controls. */
    public List<EffectSetting> getSettings() {
        return settings;
    }

    public String getDisplayName() {
        return displayName;
    }

    public String getDescription() {
        return description;
    }

    /** The mode number in Effect.frag, or -1 if the effect uses one of the engine's filters. */
    int getShaderMode() {
        return shaderMode;
    }

    /** Whether the effect works on finished pixels, so it must come after edge smoothing. */
    boolean isFinishing() {
        return finishing;
    }
}
