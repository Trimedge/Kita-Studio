package com.kitastudio.io;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.io.File;
import java.util.HashSet;
import java.util.Set;
import org.junit.jupiter.api.Test;

class PictureFormatTest {

    private static final File FOLDER = new File("/tmp/x");

    @Test
    void swapsAnotherFormatsExtension() {
        assertEquals(new File(FOLDER, "shoot.jpg"), PictureFormat.JPG.withExtension(new File(FOLDER, "shoot.png")));
    }

    @Test
    void addsTheExtensionWhenMissing() {
        assertEquals(new File(FOLDER, "shoot.png"), PictureFormat.PNG.withExtension(new File(FOLDER, "shoot")));
    }

    @Test
    void keepsItsOwnExtensionInAnyCase() {
        File typed = new File(FOLDER, "shoot.JPEG");
        assertEquals(typed, PictureFormat.JPG.withExtension(typed));
    }

    @Test
    void namesViewFilesAndNumbersClashesIgnoringCase() {
        Set<String> taken = new HashSet<>();
        File base = new File(FOLDER, "shoot.png");
        assertEquals(new File(FOLDER, "shoot - Front.png"), PictureFormat.PNG.fileForView(base, "Front", taken));
        assertEquals(new File(FOLDER, "shoot - front (2).png"), PictureFormat.PNG.fileForView(base, "front", taken));
    }

    @Test
    void cleansUnsafeAndBlankViewNames() {
        Set<String> taken = new HashSet<>();
        File base = new File(FOLDER, "shoot.png");
        assertEquals(new File(FOLDER, "shoot - a-b-c.png"), PictureFormat.PNG.fileForView(base, "a/b:c", taken));
        assertEquals(new File(FOLDER, "shoot - View.png"), PictureFormat.PNG.fileForView(base, "  ", taken));
    }
}
