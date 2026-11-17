package com.kitastudio.io;

import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Enumeration;
import java.util.List;
import java.util.stream.Stream;
import java.util.zip.CRC32;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;
import java.util.zip.ZipOutputStream;
import javax.imageio.ImageIO;

/**
 * A Kita Studio scene file (.kitas). Like a Word .docx, it is really a zip archive with a fixed layout:
 *
 * <pre>
 * mimetype              "application/vnd.kitastudio.scene+zip", first and uncompressed, so a program
 *                       can tell what the file is by reading its first bytes
 * scene.json            the scene: camera, framing, backdrop, objects, lights, effects
 * thumbnail.png         a small preview, shown next to recent scenes in the launch window
 * assets/models/N/...   a copy of each imported model (and the files it uses) or cutout picture
 * assets/backdrops/N/.. a copy of each imported backdrop picture
 * assets/set/...        a copy of an imported 3D environment and the files it uses
 * </pre>
 *
 * Because imported files travel inside the scene, it opens on another computer too. When a scene is
 * opened, the archive is unpacked into a temporary folder, which is deleted when the studio closes.
 */
public final class SceneFile {

    /** The file name ending for scenes. */
    public static final String EXTENSION = ".kitas";
    private static final String MIME_TYPE = "application/vnd.kitastudio.scene+zip";
    private static final String SCENE = "scene.json";
    private static final String THUMBNAIL = "thumbnail.png";
    private static final int THUMBNAIL_WIDTH = 320;

    // Folders scenes were unpacked into; deleted when the program ends.
    private static final List<Path> UNPACKED = new ArrayList<>();

    static {
        Runtime.getRuntime().addShutdownHook(new Thread(() -> UNPACKED.forEach(SceneFile::deleteFolder)));
    }

    private SceneFile() {
    }

    /**
     * Writes {@code scene} to {@code target}, copying every imported model and picture into the package.
     * {@code preview} may be null. The file is written beside the target first and then moved into place,
     * so a failed save never leaves a half-written scene.
     */
    public static void save(SceneData scene, BufferedImage preview, File target) throws IOException {
        SceneData packed = copyOf(scene);
        Path partial = target.toPath().resolveSibling(target.getName() + ".part");
        try (ZipOutputStream zip = new ZipOutputStream(Files.newOutputStream(partial))) {
            writeMimeType(zip);
            for (int i = 0; i < packed.objects.size(); i++) {
                SceneData.Item item = packed.objects.get(i);
                if (item.file != null) {
                    item.file = packModel(zip, new File(item.file), "assets/models/" + i + "/");
                }
            }
            if (packed.backdropFile != null) {
                File picture = new File(packed.backdropFile);
                String entry = "assets/backdrops/0/" + picture.getName();
                writeFile(zip, entry, picture.toPath());
                packed.backdropFile = entry;
            }
            if (packed.setFile != null) {
                packed.setFile = packModel(zip, new File(packed.setFile), "assets/set/");
            }
            writeBytes(zip, SCENE, SceneJson.write(packed).getBytes(StandardCharsets.UTF_8));
            if (preview != null) {
                writeBytes(zip, THUMBNAIL, png(shrink(preview)));
            }
        } catch (IOException e) {
            Files.deleteIfExists(partial);
            throw e;
        }
        moveIntoPlace(partial, target.toPath());
    }

    /**
     * Opens a scene: unpacks it into a temporary folder and returns its contents, with the paths of
     * packed models and pictures pointing into that folder.
     */
    public static SceneData load(File file) throws IOException {
        Path folder = Files.createTempDirectory("kitas-");
        UNPACKED.add(folder);
        SceneData scene;
        try (ZipFile zip = new ZipFile(file)) {
            checkMimeType(zip, file);
            unpack(zip, folder);
            try (InputStream in = Files.newInputStream(folder.resolve(SCENE))) {
                scene = SceneJson.read(in);
            }
        } catch (java.util.zip.ZipException e) {
            throw new IOException(file.getName() + " is not a Kita Studio scene", e);
        }
        for (SceneData.Item item : scene.objects) {
            if (item.file != null) {
                item.file = folder.resolve(item.file).toString();
            }
        }
        if (scene.backdropFile != null) {
            scene.backdropFile = folder.resolve(scene.backdropFile).toString();
        }
        if (scene.setFile != null) {
            scene.setFile = folder.resolve(scene.setFile).toString();
        }
        return scene;
    }

    /** The preview stored in a scene file, or null if it has none or cannot be read. */
    public static BufferedImage readThumbnail(File file) {
        try (ZipFile zip = new ZipFile(file)) {
            ZipEntry entry = zip.getEntry(THUMBNAIL);
            if (entry == null) {
                return null;
            }
            try (InputStream in = zip.getInputStream(entry)) {
                return ImageIO.read(in);
            }
        } catch (IOException e) {
            return null;
        }
    }

    // ----- Writing -----

    // The mimetype entry must be stored, not compressed, so its text sits plainly at the start of the file.
    // Stored entries need their size and checksum written up front.
    private static void writeMimeType(ZipOutputStream zip) throws IOException {
        byte[] text = MIME_TYPE.getBytes(StandardCharsets.US_ASCII);
        CRC32 checksum = new CRC32();
        checksum.update(text);
        ZipEntry entry = new ZipEntry("mimetype");
        entry.setMethod(ZipEntry.STORED);
        entry.setSize(text.length);
        entry.setCompressedSize(text.length);
        entry.setCrc(checksum.getValue());
        zip.putNextEntry(entry);
        zip.write(text);
        zip.closeEntry();
    }

    // Copies a model and every file it uses into {@code folder}, keeping their places relative to each
    // other, and returns the model's path inside the package.
    private static String packModel(ZipOutputStream zip, File model, String folder) throws IOException {
        for (String relative : SceneAssets.filesFor(model)) {
            writeFile(zip, folder + relative, model.toPath().resolveSibling(relative));
        }
        return folder + model.getName();
    }

    private static void writeFile(ZipOutputStream zip, String entry, Path file) throws IOException {
        zip.putNextEntry(new ZipEntry(entry));
        Files.copy(file, zip);
        zip.closeEntry();
    }

    private static void writeBytes(ZipOutputStream zip, String entry, byte[] bytes) throws IOException {
        zip.putNextEntry(new ZipEntry(entry));
        zip.write(bytes);
        zip.closeEntry();
    }

    private static void moveIntoPlace(Path partial, Path target) throws IOException {
        try {
            Files.move(partial, target, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
        } catch (AtomicMoveNotSupportedException e) {
            Files.move(partial, target, StandardCopyOption.REPLACE_EXISTING);
        }
    }

    // A copy whose file paths can be changed to paths inside the package without touching the original.
    private static SceneData copyOf(SceneData scene) {
        SceneData copy = new SceneData();
        copy.position = scene.position.clone();
        copy.rotation = scene.rotation.clone();
        copy.focalLength = scene.focalLength;
        copy.locked = scene.locked;
        copy.exposure = scene.exposure;
        copy.whiteBalance = scene.whiteBalance;
        copy.aspect = scene.aspect;
        copy.thirds = scene.thirds;
        copy.premadeBackdrop = scene.premadeBackdrop;
        copy.backdropFile = scene.backdropFile;
        copy.floor = scene.floor;
        copy.setKind = scene.setKind;
        copy.setName = scene.setName;
        copy.setColour = scene.setColour.clone();
        copy.setFile = scene.setFile;
        copy.setX = scene.setX;
        copy.setZ = scene.setZ;
        copy.setTurn = scene.setTurn;
        copy.setScale = scene.setScale;
        for (SceneData.Item item : scene.objects) {
            SceneData.Item each = new SceneData.Item();
            each.kind = item.kind;
            each.builtIn = item.builtIn;
            each.file = item.file;
            each.text = item.text;
            each.colour = item.colour.clone();
            each.x = item.x;
            each.z = item.z;
            each.turn = item.turn;
            each.size = item.size;
            copy.objects.add(each);
        }
        copy.lights.addAll(scene.lights);
        copy.layers.addAll(scene.layers);
        return copy;
    }

    private static BufferedImage shrink(BufferedImage picture) {
        if (picture.getWidth() <= THUMBNAIL_WIDTH) {
            return picture;
        }
        int height = Math.max(1, Math.round((float) picture.getHeight() * THUMBNAIL_WIDTH / picture.getWidth()));
        BufferedImage small = new BufferedImage(THUMBNAIL_WIDTH, height, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = small.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        g.drawImage(picture, 0, 0, THUMBNAIL_WIDTH, height, null);
        g.dispose();
        return small;
    }

    private static byte[] png(BufferedImage picture) throws IOException {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        ImageIO.write(picture, "png", bytes);
        return bytes.toByteArray();
    }

    // ----- Reading -----

    private static void checkMimeType(ZipFile zip, File file) throws IOException {
        ZipEntry entry = zip.getEntry("mimetype");
        String type = "";
        if (entry != null) {
            try (InputStream in = zip.getInputStream(entry)) {
                type = new String(in.readAllBytes(), StandardCharsets.US_ASCII).trim();
            }
        }
        if (!MIME_TYPE.equals(type) || zip.getEntry(SCENE) == null) {
            throw new IOException(file.getName() + " is not a Kita Studio scene");
        }
    }

    // Unpacks every entry into {@code folder}. Entries are checked so a damaged or tampered archive cannot
    // write outside the folder (for example with a name like "../../something").
    private static void unpack(ZipFile zip, Path folder) throws IOException {
        Enumeration<? extends ZipEntry> entries = zip.entries();
        while (entries.hasMoreElements()) {
            ZipEntry entry = entries.nextElement();
            Path destination = folder.resolve(entry.getName()).normalize();
            if (!destination.startsWith(folder)) {
                throw new IOException("The scene contains a file with an unsafe name: " + entry.getName());
            }
            if (entry.isDirectory()) {
                Files.createDirectories(destination);
                continue;
            }
            Files.createDirectories(destination.getParent());
            try (InputStream in = zip.getInputStream(entry); OutputStream out = Files.newOutputStream(destination)) {
                in.transferTo(out);
            }
        }
    }

    private static void deleteFolder(Path folder) {
        try (Stream<Path> paths = Files.walk(folder)) {
            paths.sorted(Comparator.reverseOrder()).forEach(path -> path.toFile().delete());
        } catch (IOException e) {
            // A temporary folder left behind is harmless; the system clears its temp folder eventually.
        }
    }
}
