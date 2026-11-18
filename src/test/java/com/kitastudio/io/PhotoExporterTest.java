package com.kitastudio.io;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.image.BufferedImage;
import java.io.File;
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

    private static final String DETAILS = "Focal length: 85 mm";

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

    @Test
    void storesDetailsAsPngText() throws IOException {
        File file = folder.resolve("shot.png").toFile();
        PhotoExporter.Outcome outcome = PhotoExporter.write(noise(), file,
                new ExportOptions(PictureFormat.PNG, 0.9f), DETAILS);

        assertTrue(outcome.done());
        assertTrue(outcome.message().startsWith("Saved"), outcome.message());
        boolean found = false;
        NodeList entries = nodes(file, "javax_imageio_png_1.0", "tEXtEntry");
        for (int i = 0; i < entries.getLength(); i++) {
            Element entry = (Element) entries.item(i);
            found |= "Description".equals(entry.getAttribute("keyword")) && DETAILS.equals(entry.getAttribute("value"));
        }
        assertTrue(found);
    }

    @Test
    void usesJpgQualityAndStoresDetailsAsComment() throws IOException {
        File low = folder.resolve("low.jpg").toFile();
        File high = folder.resolve("high.jpg").toFile();
        assertTrue(PhotoExporter.write(noise(), low, new ExportOptions(PictureFormat.JPG, 0.3f), DETAILS).done());
        assertTrue(PhotoExporter.write(noise(), high, new ExportOptions(PictureFormat.JPG, 1f), DETAILS).done());

        assertTrue(high.length() > low.length(), low.length() + " vs " + high.length());
        Node comment = nodes(high, "javax_imageio_jpeg_image_1.0", "com").item(0);
        assertTrue(((Element) comment).getAttribute("comment").contains(DETAILS));
    }

    @Test
    void reportsFailureForMissingFolder() {
        File file = folder.resolve("missing").resolve("shot.png").toFile();
        assertFalse(PhotoExporter.write(noise(), file, new ExportOptions(PictureFormat.PNG, 0.9f), null).done());
    }
}
