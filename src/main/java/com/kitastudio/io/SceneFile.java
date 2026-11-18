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
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;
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

/** A .kitas scene file: a zip holding scene.json, a thumbnail and copies of imported files (see the wiki). */
public final class SceneFile {

    public static final String EXTENSION = ".kitas";
    private static final String MIME_TYPE = "application/vnd.kitastudio.scene+zip";
    private static final String SCENE = "scene.json";
    private static final String THUMBNAIL = "thumbnail.png";
    private static final int THUMBNAIL_WIDTH = 320;

    // Folders scenes were unpacked into; deleted when the program ends.
    private static final List<Path> UNPACKED = new ArrayList<>();
    // Limits on what a scene package may unpack, so a booby-trapped file cannot fill the disk (a "zip bomb").
    private static final long MAX_UNPACKED_BYTES = 2L * 1024 * 1024 * 1024;
    private static final int MAX_ENTRIES = 10_000;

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
        // A fresh file, never one already there: a ".part" left as a link by someone else (in a shared folder)
        // would otherwise make the save write through it into another file.
        Files.deleteIfExists(partial);
        try (ZipOutputStream zip = new ZipOutputStream(
                Files.newOutputStream(partial, StandardOpenOption.CREATE_NEW, StandardOpenOption.WRITE))) {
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
            discard(folder);
            throw new IOException(file.getName() + " is not a Kita Studio scene", e);
        } catch (IOException e) {
            // A refused or broken package should not leave its half-unpacked files behind until the studio closes.
            discard(folder);
            throw e;
        }
        // Paths in scene.json must stay inside the package. A shared scene naming any other file (an absolute
        // path, or "../..") could otherwise make the studio read the user's own files, and a later save copy
        // them into a package the user then passes on. Such entries are dropped.
        for (SceneData.Item item : scene.objects) {
            item.file = inside(folder, item.file);
        }
        scene.backdropFile = inside(folder, scene.backdropFile);
        scene.setFile = inside(folder, scene.setFile);
        return scene;
    }

    // {@code path} (from scene.json) resolved inside {@code folder}, or null if it is missing or points elsewhere.
    private static String inside(Path folder, String path) {
        if (path == null) {
            return null;
        }
        Path resolved = folder.resolve(path).normalize();
        return resolved.startsWith(folder) && Files.isRegularFile(resolved, LinkOption.NOFOLLOW_LINKS)
                ? resolved.toString() : null;
    }

    private static void discard(Path folder) {
        deleteFolder(folder);
        UNPACKED.remove(folder);
    }

    /** The preview stored in a scene file, or null if it has none or cannot be read. */
    public static BufferedImage readThumbnail(File file) {
        try (ZipFile zip = new ZipFile(file)) {
            ZipEntry entry = zip.getEntry(THUMBNAIL);
            if (entry == null) {
                return null;
            }
            try (InputStream in = zip.getInputStream(entry)) {
                return ImageImporter.read(in);
            }
        } catch (IOException e) {
            return null;
        }
    }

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
        copy.aperture = scene.aperture;
        copy.focusDistance = scene.focusDistance;
        copy.locked = scene.locked;
        copy.exposure = scene.exposure;
        copy.whiteBalance = scene.whiteBalance;
        copy.contrast = scene.contrast;
        copy.highlights = scene.highlights;
        copy.shadows = scene.shadows;
        copy.whites = scene.whites;
        copy.blacks = scene.blacks;
        copy.aspect = scene.aspect;
        copy.aspectWidth = scene.aspectWidth;
        copy.aspectHeight = scene.aspectHeight;
        copy.guide = scene.guide;
        copy.guideTurn = scene.guideTurn;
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
            each.y = item.y;
            each.z = item.z;
            each.turn = item.turn;
            each.size = item.size;
            each.locked = item.locked;
            copy.objects.add(each);
        }
        copy.lights.addAll(scene.lights);
        copy.layers.addAll(scene.layers);
        copy.views.addAll(scene.views);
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
        long unpacked = 0;
        int count = 0;
        byte[] buffer = new byte[64 * 1024];
        while (entries.hasMoreElements()) {
            ZipEntry entry = entries.nextElement();
            if (++count > MAX_ENTRIES) {
                throw new IOException("The scene holds too many files");
            }
            Path destination = folder.resolve(entry.getName()).normalize();
            if (!destination.startsWith(folder)) {
                throw new IOException("The scene contains a file with an unsafe name: " + entry.getName());
            }
            if (entry.isDirectory()) {
                Files.createDirectories(destination);
                continue;
            }
            Files.createDirectories(destination.getParent());
            // Counts what is really unpacked, since the sizes an archive claims can be false.
            try (InputStream in = zip.getInputStream(entry); OutputStream out = Files.newOutputStream(destination)) {
                int read;
                while ((read = in.read(buffer)) > 0) {
                    unpacked += read;
                    if (unpacked > MAX_UNPACKED_BYTES) {
                        throw new IOException("The scene unpacks to more than 2 GB");
                    }
                    out.write(buffer, 0, read);
                }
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
