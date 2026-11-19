package com.kitastudio.io;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.image.BufferedImage;
import java.io.File;
import java.nio.file.Files;
import java.nio.charset.StandardCharsets;
import java.io.IOException;
import java.nio.file.Path;
import java.util.Random;
import javax.imageio.ImageIO;
import javax.imageio.ImageReader;
import javax.imageio.stream.ImageInputStream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.w3c.dom.Element;
import org.w3c.dom.Node;
import org.w3c.dom.NodeList;

class PhotoExporterTest {

    private static final String SHOT = "Focal length: 85 mm";
    // Non-Latin text, which plain PNG text and the JPG comment attribute would mangle.
    private static final PictureDetails DETAILS = new PictureDetails("Café 東京", "Siti Nurhaliza",
            "© 2026 Siti", "Morning light on the bust", SHOT);

    @TempDir
    Path folder;

    // Noise, so JPG quality makes a clear difference to the file size.
    private static BufferedImage noise() {
        BufferedImage picture = new BufferedImage(64, 64, BufferedImage.TYPE_INT_RGB);
        Random random = new Random(7);
        for (int y = 0; y < 64; y++) {
            for (int x = 0; x < 64; x++) {
                picture.setRGB(x, y, random.nextInt(0x1000000));
            }
        }
        return picture;
    }

    private static NodeList nodes(File file, String tree, String name) throws IOException {
        try (ImageInputStream in = ImageIO.createImageInputStream(file)) {
            ImageReader reader = ImageIO.getImageReaders(in).next();
            reader.setInput(in);
            Element root = (Element) reader.getImageMetadata(0).getAsTree(tree);
            reader.dispose();
            return root.getElementsByTagName(name);
        }
    }

    private static String pngText(File file, String chunk, String keyword) throws IOException {
        NodeList entries = nodes(file, "javax_imageio_png_1.0", chunk + "Entry");
        for (int i = 0; i < entries.getLength(); i++) {
            Element entry = (Element) entries.item(i);
            if (keyword.equals(entry.getAttribute("keyword"))) {
                return entry.getAttribute(chunk.equals("iTXt") ? "text" : "value");
            }
        }
        return null;
    }

    @Test
    void storesNotesAndShotSettingsAsPngText() throws IOException {
        File file = folder.resolve("shot.png").toFile();
        PhotoExporter.Outcome outcome = PhotoExporter.write(noise(), file,
                new ExportOptions(PictureFormat.PNG, 0.9f), DETAILS);

        assertTrue(outcome.done());
        assertTrue(outcome.message().startsWith("Saved"), outcome.message());
        assertFalse(outcome.message().contains("without"), outcome.message());
        assertEquals("Café 東京", pngText(file, "iTXt", "Title"));
        assertEquals("Siti Nurhaliza", pngText(file, "iTXt", "Author"));
        assertEquals("© 2026 Siti", pngText(file, "iTXt", "Copyright"));
        assertEquals("Morning light on the bust", pngText(file, "iTXt", "Description"));
        assertEquals(SHOT, pngText(file, "tEXt", "Comment"));
    }

    @Test
    void leavesBlankNotesOut() throws IOException {
        File file = folder.resolve("plain.png").toFile();
        assertTrue(PhotoExporter.write(noise(), file, new ExportOptions(PictureFormat.PNG, 0.9f),
                new PictureDetails("", null, " ", "", SHOT)).done());
        assertEquals(0, nodes(file, "javax_imageio_png_1.0", "iTXtEntry").getLength());
        assertEquals(SHOT, pngText(file, "tEXt", "Comment"));
    }

    @Test
    void usesJpgQualityAndStoresDetailsAsComment() throws IOException {
        File low = folder.resolve("low.jpg").toFile();
        File high = folder.resolve("high.jpg").toFile();
        assertTrue(PhotoExporter.write(noise(), low, new ExportOptions(PictureFormat.JPG, 0.3f), DETAILS).done());
        assertTrue(PhotoExporter.write(noise(), high, new ExportOptions(PictureFormat.JPG, 1f), DETAILS).done());

        assertTrue(high.length() > low.length(), low.length() + " vs " + high.length());
        // Read as raw bytes: the reader's own comment text decodes them as Latin-1.
        String fileText = new String(Files.readAllBytes(high.toPath()), StandardCharsets.UTF_8);
        assertTrue(fileText.contains("Title: Café 東京\nPhotographer: Siti Nurhaliza\nCopyright: © 2026 Siti\n"
                + "Morning light on the bust\n"), "comment missing");
        assertTrue(fileText.contains(SHOT));
    }

    @Test
    void reportsFailureForMissingFolder() {
        File file = folder.resolve("missing").resolve("shot.png").toFile();
        assertFalse(PhotoExporter.write(noise(), file, new ExportOptions(PictureFormat.PNG, 0.9f), null).done());
    }
}
