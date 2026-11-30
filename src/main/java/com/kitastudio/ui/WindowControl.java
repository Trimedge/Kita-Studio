package com.kitastudio.ui;

/** Hides and shows the studio window; engine thread only. Main implements it. */
public interface WindowControl {

    void hide();

    void show();

    boolean isHidden();
}
