package com.kitastudio.lights;

import com.jme3.shadow.AbstractShadowFilter;

/**
 * Whatever draws the finished picture and can blend shadows into it.
 *
 * Shadows are drawn as a step of the picture's post-processing (together with effects such as bloom),
 * because shadows must be added before those effects are applied. The lights part creates the shadows;
 * the camera part owns the post-processing; this small interface connects the two without either
 * having to know the other's details.
 */
public interface ShadowHost {

    void addShadow(AbstractShadowFilter<?> shadow);

    void removeShadow(AbstractShadowFilter<?> shadow);
}
