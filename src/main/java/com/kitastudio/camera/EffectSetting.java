package com.kitastudio.camera;

/** One effect control in display units; only ever append to an effect's list, as scenes save values in order. */
public record EffectSetting(String name, String format, float min, float max, float defaultValue, float step) {
}
