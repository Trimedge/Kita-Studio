package com.kitastudio.io;

import java.util.ArrayList;
import java.util.List;

/** A saved look: the effect layers and tone sliders, without anything about the shot itself. */
public class LookData {
    public String name;
    public float contrast;
    public float highlights;
    public float shadows;
    public float whites;
    public float blacks;
    /** LUT paths point at the copies kept beside the look. */
    public final List<SceneData.LayerItem> layers = new ArrayList<>();
}
