package com.kitastudio.lights;

import com.jme3.shadow.AbstractShadowFilter;

/** Lets the lights part hand its shadows to the camera part's post-processing without knowing its details. */
public interface ShadowHost {

    void addShadow(AbstractShadowFilter<?> shadow);

    void removeShadow(AbstractShadowFilter<?> shadow);
}
