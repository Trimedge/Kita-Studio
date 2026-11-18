package com.kitastudio.camera;

/**
 * One control an effect has besides Strength, in the units it is shown in (for example 35 for "35%"), which is
 * also how layers store and save it. Each effect's list is only ever added to at the end, as scenes save the values
 * in order.
 */
public record EffectSetting(String name, String format, float min, float max, float defaultValue, float step) {
}
