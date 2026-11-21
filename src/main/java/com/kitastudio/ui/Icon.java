package com.kitastudio.ui;

/** Lucide icons (lucide.dev, ISC licence); each code is in Icons/lucide-codepoints.properties. */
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
    CHEVRON_DOWN("chevron-down"),
    MENU("menu"),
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
    DISC("disc"),
    SQUARE("square"),
    RESET("rotate-ccw"),
    LAYERS("layers"),
    APERTURE("aperture"),
    FOCUS("focus"),
    WAND("wand-sparkles"),
    MONITOR("monitor"),
    CROP("crop"),
    GAUGE("gauge"),
    SLIDERS("sliders-horizontal"),
    PALETTE("palette"),
    CHECK("check"),
    UNDO("undo-2"),
    REDO("redo-2"),
    NOTES("notebook-pen"),
    COMMENTS("message-square-text"),
    SEND("send"),
    MAP("map");

    private final String lucideName;

    Icon(String lucideName) {
        this.lucideName = lucideName;
    }

    String getLucideName() {
        return lucideName;
    }
}
