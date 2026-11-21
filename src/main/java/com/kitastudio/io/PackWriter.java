package com.kitastudio.io;

import java.io.File;
import java.io.IOException;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

/** Writes a .kitapack from a pack whose files are anywhere on disk, copying each one in with the files it needs. */
public final class PackWriter {

    private PackWriter() {
    }

    /**
     * {@code pack}'s item files and look LUTs are absolute paths, as {@link PackLibrary} reads them; the pack's
     * own look files are not used. Slow for big packs: call it off the engine thread and Swing's.
     */
    public static void write(PackData pack, File target) throws IOException {
        if (pack.name == null || pack.name.isBlank()) {
            throw new IOException("The pack needs a name");
        }
        PackData written = new PackData();
        written.name = pack.name.strip();
        written.author = blankToNull(pack.author);
        written.description = blankToNull(pack.description);
        // Written beside the target first, so a failed write never leaves half a pack under its name.
        Path part = target.toPath().resolveSibling(target.getName() + ".part");
        Set<String> taken = new HashSet<>();
        try (OutputStream out = Files.newOutputStream(part); ZipOutputStream zip = new ZipOutputStream(out)) {
            for (PackData.Item model : pack.models) {
                written.models.add(addModel(zip, "models/", model, taken));
            }
            for (PackData.Item set : pack.sets) {
                written.sets.add(addModel(zip, "sets/", set, taken));
            }
            for (PackData.Item backdrop : pack.backdrops) {
                File source = existing(backdrop);
                String path = unique("backdrops/", source.getName(), taken);
                putFile(zip, path, source.toPath());
                written.backdrops.add(item(name(backdrop, source), path));
            }
            written.setups.addAll(pack.setups);
            Map<Path, String> luts = new HashMap<>();
            for (LookData look : pack.looks) {
                written.lookFiles.add(addLook(zip, look, luts, taken));
            }
            putBytes(zip, PackLibrary.MANIFEST, SceneJson.writePack(written).getBytes(StandardCharsets.UTF_8));
        } catch (IOException e) {
            Files.deleteIfExists(part);
            throw e;
        }
        Files.move(part, target.toPath(), StandardCopyOption.REPLACE_EXISTING);
    }

    // Each model gets its own folder, so textures with the same name in two models never clash.
    private static PackData.Item addModel(ZipOutputStream zip, String kind, PackData.Item model, Set<String> taken)
            throws IOException {
        File source = existing(model);
        String folder = unique(kind, LookLibrary.safeStem(name(model, source), "_model"), taken);
        for (String file : SceneAssets.filesFor(source)) {
            putFile(zip, folder + "/" + file, source.toPath().resolveSibling(file));
        }
        return item(name(model, source), folder + "/" + source.getName());
    }

    // A LUT used by several looks is stored once.
    private static String addLook(ZipOutputStream zip, LookData look, Map<Path, String> luts, Set<String> taken)
            throws IOException {
        LookData copy = new LookData();
        copy.name = look.name;
        copy.contrast = look.contrast;
        copy.highlights = look.highlights;
        copy.shadows = look.shadows;
        copy.whites = look.whites;
        copy.blacks = look.blacks;
        for (SceneData.LayerItem layer : look.layers) {
            SceneData.LayerItem layerCopy = layer.copy();
            if (layer.lut != null) {
                Path source = layer.lut.isEmpty() ? null : Path.of(layer.lut).toAbsolutePath().normalize();
                if (source == null || !Files.isRegularFile(source, LinkOption.NOFOLLOW_LINKS)) {
                    throw new IOException("The look \u201C" + look.name + "\u201D uses a LUT that is missing");
                }
                String path = luts.get(source);
                if (path == null) {
                    path = unique("luts/", source.getFileName().toString(), taken);
                    putFile(zip, path, source);
                    luts.put(source, path);
                }
                layerCopy.lut = path;
            }
            copy.layers.add(layerCopy);
        }
        String path = unique("looks/", LookLibrary.fileName(look.name), taken);
        putBytes(zip, path, SceneJson.writeLook(copy).getBytes(StandardCharsets.UTF_8));
        return path;
    }

    private static File existing(PackData.Item item) throws IOException {
        File file = item.file == null ? null : new File(item.file);
        if (file == null || !file.isFile()) {
            throw new IOException("\u201C" + item.name + "\u201D is missing: " + item.file);
        }
        return file;
    }

    private static String name(PackData.Item item, File source) {
        return item.name == null || item.name.isBlank() ? source.getName() : item.name.strip();
    }

    private static PackData.Item item(String name, String file) {
        PackData.Item item = new PackData.Item();
        item.name = name;
        item.file = file;
        return item;
    }

    // "brick.jpg", then "brick 2.jpg"; compared without case, as Windows and macOS do.
    private static String unique(String folder, String name, Set<String> taken) {
        int dot = name.lastIndexOf('.');
        String stem = dot > 0 ? name.substring(0, dot) : name;
        String extension = dot > 0 ? name.substring(dot) : "";
        String candidate = folder + name;
        for (int number = 2; !taken.add(candidate.toLowerCase(Locale.ROOT)); number++) {
            candidate = folder + stem + " " + number + extension;
        }
        return candidate;
    }

    private static void putFile(ZipOutputStream zip, String path, Path source) throws IOException {
        zip.putNextEntry(new ZipEntry(path));
        Files.copy(source, zip);
        zip.closeEntry();
    }

    private static void putBytes(ZipOutputStream zip, String path, byte[] bytes) throws IOException {
        zip.putNextEntry(new ZipEntry(path));
        zip.write(bytes);
        zip.closeEntry();
    }

    private static String blankToNull(String text) {
        return text == null || text.isBlank() ? null : text.strip();
    }
}
