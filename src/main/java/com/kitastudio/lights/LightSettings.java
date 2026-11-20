package com.kitastudio.lights;

/** One light's settings as plain values, to copy a set of lights or bring it back later. */
public record LightSettings(Equipment equipment, boolean castsShadows, float angle, float height,
                            float distance, float stops, float kelvin, float size,
                            ReflectorSurface surface, boolean locked) { }
