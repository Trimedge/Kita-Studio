package com.kitastudio.ui;

/**
 * The icons the interface uses, from the Lucide icon set (lucide.dev, ISC licence).
 * Each one is a letter in the Lucide font; its code is listed in Icons/lucide-codepoints.properties.
 */
enum Icon {
    TRASH("trash-2"),
    PLUS("plus"),
    MINUS("minus"),
    CLOSE("x"),
    LOCK("lock"),
    UNLOCK("lock-open"),
    EYE("eye"),
    EYE_OFF("eye-off"),
    IMAGE("image"),
    IMAGE_PLUS("image-plus"),
    BOX("box"),
    PACKAGE_PLUS("package-plus"),
    LIGHTBULB("lightbulb"),
    CAMERA("camera"),
    SPARKLES("sparkles"),
    SETTINGS("settings"),
    CHEVRON_LEFT("chevron-left"),
    CHEVRON_RIGHT("chevron-right"),
    CHEVRON_UP("chevron-up"),
    CHEVRON_DOWN("chevron-down"),
    HELP("circle-help"),
    BUG("bug"),
    INFO("info"),
    HEART("heart"),
    EXTERNAL_LINK("external-link"),
    COPY("copy"),
    KEYBOARD("keyboard"),
    TYPE("type"),
    SCISSORS("scissors"),
    ARMCHAIR("armchair"),
    PANEL_LEFT_CLOSE("panel-left-close"),
    PANEL_LEFT_OPEN("panel-left-open"),
    PANEL_RIGHT_CLOSE("panel-right-close"),
    PANEL_RIGHT_OPEN("panel-right-open"),
    DOWNLOAD("download"),
    UPLOAD("upload"),
    GRID("grid-3x3"),
    SUN("sun"),
    LAMP("lamp"),
    FOLDER_OPEN("folder-open"),
    SAVE("save"),
    NEW_FILE("file-plus"),
    HISTORY("history"),
    MAXIMIZE("maximize-2"),
    FLASHLIGHT("flashlight"),
    SQUARE("square"),
    RESET("rotate-ccw"),
    LAYERS("layers"),
    APERTURE("aperture"),
    WAND("wand-sparkles"),
    MONITOR("monitor"),
    CROP("crop"),
    GAUGE("gauge"),
    SLIDERS("sliders-horizontal"),
    PALETTE("palette"),
    CHECK("check");

    private final String lucideName;

    Icon(String lucideName) {
        this.lucideName = lucideName;
    }

    String getLucideName() {
        return lucideName;
    }
}
