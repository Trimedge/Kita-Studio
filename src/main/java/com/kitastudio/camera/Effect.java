package com.kitastudio.camera;

/**
 * The picture effects a user can stack as layers (see {@link EffectLayer}), each with one Strength
 * from 0 to 1. Listed in a sensible order to pick from: first effects that change the scene's light
 * (ambient occlusion, haze, bloom), then drawing styles, then colour looks, then effects that work on
 * the finished pixels (dither, halftone, grain).
 *
 * Effects with a shader mode are drawn by our own shader (MatDefs/Effects/Effect.frag);
 * the others use the engine's ready-made filters.
 */
public enum Effect {
    AMBIENT_OCCLUSION("Soft contact shadows", "Darkens creases and where things touch", -1, false),
    HAZE("Haze", "Distant things fade into a light mist", -1, false),
    BLOOM("Bloom", "Bright areas glow softly", -1, false),
    OUTLINE("Ink outline", "Dark cartoon edges around shapes", -1, false),
    CROSS_HATCH("Cross-hatch", "A pen drawing made of crossing lines", -1, false),
    POSTERIZE("Posterize", "Fewer, flatter colours, like a print", -1, false),
    ZOOM_BLUR("Zoom blur", "Streaks out from the centre", -1, false),
    BLACK_AND_WHITE("Black & white", "Removes the colour", 4, false),
    SEPIA("Sepia", "The warm brown of old photographs", 5, false),
    CHROMATIC("Colour fringe", "Red and blue edges, like a cheap lens", 6, true),
    DITHER("Dither", "Few colours and a retro dot pattern", 1, true),
    HALFTONE("Halftone", "Printed newspaper dots", 8, true),
    PIXELATE("Pixelate", "Big square pixels", 7, true),
    SCANLINES("Scanlines", "The lines of an old TV screen", 9, true),
    FILM_GRAIN("Film grain", "Fine random speckle, like film", 2, true),
    VIGNETTE("Vignette", "Darker corners draw the eye inwards", 3, true);

    private final String displayName;
    private final String description;
    private final int shaderMode;
    private final boolean finishing;

    Effect(String displayName, String description, int shaderMode, boolean finishing) {
        this.displayName = displayName;
        this.description = description;
        this.shaderMode = shaderMode;
        this.finishing = finishing;
    }

    public String getDisplayName() {
        return displayName;
    }

    /** One line saying what the effect does. */
    public String getDescription() {
        return description;
    }

    /** The mode number in Effect.frag, or -1 if the effect uses one of the engine's filters. */
    int getShaderMode() {
        return shaderMode;
    }

    /**
     * Whether the effect works on the finished pixels (and so comes after edge smoothing,
     * which would otherwise blur away its pattern).
     */
    boolean isFinishing() {
        return finishing;
    }
}
