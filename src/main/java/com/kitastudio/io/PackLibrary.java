package com.kitastudio.io;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.stream.Stream;
import java.util.zip.ZipException;
import java.util.zip.ZipFile;

/** Installed content packs: one folder each, unpacked from a .kitapack (zip) file with a pack.json inside. */
public final class PackLibrary {

    private static final Logger LOG = Logger.getLogger(PackLibrary.class.getName());
    public static final String EXTENSION = ".kitapack";
    public static final String MANIFEST = "pack.json";
    private static final Set<String> MODEL_TYPES = Set.of("gltf", "glb", "obj");
    private static final Set<String> PICTURE_TYPES = Set.of("jpg", "jpeg", "png");

    private final Path folder;

    public PackLibrary(Path folder) {
        this.folder = folder.toAbsolutePath().normalize();
    }

    /** In the per-user application data folder, beside the saved looks. */
    public static PackLibrary forUser() {
        return new PackLibrary(LookLibrary.userDataFolder().resolve("packs"));
    }

    /** Sorted by name; a pack that cannot be read is logged and its folder name added to {@code problems}. */
    public List<PackData> list(List<String> problems) {
        List<PackData> packs = new ArrayList<>();
        if (!Files.isDirectory(folder)) {
            return packs;
        }
        try (Stream<Path> children = Files.list(folder)) {
            for (Path child : children.toList()) {
                String name = child.getFileName().toString();
                // Dot folders are installs still being unpacked.
                if (name.startsWith(".") || !Files.isDirectory(child, LinkOption.NOFOLLOW_LINKS)) {
                    continue;
                }
                try {
                    packs.add(read(child));
                } catch (IOException e) {
                    LOG.log(Level.WARNING, "Could not read the pack in " + child, e);
                    problems.add(name);
                }
            }
        } catch (IOException e) {
            LOG.log(Level.WARNING, "Could not list the packs in " + folder, e);
        }
        packs.sort(Comparator.comparing(pack -> pack.name.toLowerCase(Locale.ROOT)));
        return packs;
    }

    /**
     * Unpacks {@code file} and checks it before it replaces a pack of the same name. Slow for big packs:
     * call it off the engine thread.
     */
    public PackData install(File file) throws IOException {
        Files.createDirectories(folder);
        Path unpacked = Files.createTempDirectory(folder, ".adding-");
        try {
            try (ZipFile zip = new ZipFile(file)) {
                SceneFile.unpack(zip, unpacked, "pack");
            } catch (ZipException e) {
                throw new IOException(file.getName() + " is not a Kita Studio pack", e);
            }
            Path root = packRoot(unpacked, file);
            PackData pack = read(root);
            Path target = folder.resolve(LookLibrary.safeStem(pack.name, "_pack"));
            if (Files.exists(target, LinkOption.NOFOLLOW_LINKS)) {
                SceneFile.deleteFolder(target);
            }
            Files.move(root, target);
            return read(target);
        } finally {
            if (Files.exists(unpacked, LinkOption.NOFOLLOW_LINKS)) {
                SceneFile.deleteFolder(unpacked);
            }
        }
    }

    public void remove(PackData pack) throws IOException {
        if (pack.folder == null || !folder.equals(pack.folder.getParent())) {
            throw new IOException(pack.name + " is not in the packs folder");
        }
        SceneFile.deleteFolder(pack.folder);
        if (Files.exists(pack.folder, LinkOption.NOFOLLOW_LINKS)) {
            throw new IOException("Some of its files are in use or read-only");
        }
    }

    /** Whether {@code file} belongs to an installed pack, so removing that pack would take it away. */
    public static boolean contains(PackData pack, File file) {
        return file != null && file.toPath().toAbsolutePath().normalize().startsWith(pack.folder);
    }

    // Zipping a folder often puts everything one folder down; that is accepted too.
    private static Path packRoot(Path unpacked, File file) throws IOException {
        if (Files.isRegularFile(unpacked.resolve(MANIFEST), LinkOption.NOFOLLOW_LINKS)) {
            return unpacked;
        }
        try (Stream<Path> children = Files.list(unpacked)) {
            List<Path> all = children.toList();
            if (all.size() == 1 && Files.isRegularFile(all.get(0).resolve(MANIFEST), LinkOption.NOFOLLOW_LINKS)) {
                return all.get(0);
            }
        }
        throw new IOException(file.getName() + " has no " + MANIFEST + ", so it is not a Kita Studio pack");
    }

    // Files outside the pack or of the wrong type are left out, so a pack can never point at the user's own files.
    static PackData read(Path packFolder) throws IOException {
        Path root = packFolder.toAbsolutePath().normalize();
        Path manifest = root.resolve(MANIFEST);
        if (!Files.isRegularFile(manifest, LinkOption.NOFOLLOW_LINKS)) {
            throw new IOException(root.getFileName() + " has no " + MANIFEST);
        }
        PackData pack;
        try (InputStream in = Files.newInputStream(manifest)) {
            pack = SceneJson.readPack(in, root.getFileName().toString());
        }
        pack.folder = root;
        keepInside(root, pack.models, MODEL_TYPES);
        keepInside(root, pack.backdrops, PICTURE_TYPES);
        keepInside(root, pack.sets, MODEL_TYPES);
        for (String lookFile : pack.lookFiles) {
            Path look = inside(root, lookFile);
            if (look == null || !lookFile.toLowerCase(Locale.ROOT).endsWith(LookLibrary.EXTENSION)) {
                LOG.warning(pack.name + ": left out the look " + lookFile);
                continue;
            }
            pack.looks.add(readLook(root, look));
        }
        return pack;
    }

    private static void keepInside(Path root, List<PackData.Item> items, Set<String> types) {
        items.removeIf(item -> {
            Path file = inside(root, item.file);
            String type = item.file.substring(item.file.lastIndexOf('.') + 1).toLowerCase(Locale.ROOT);
            if (file == null || !types.contains(type)) {
                LOG.warning(root.getFileName() + ": left out " + item.file);
                return true;
            }
            item.file = file.toString();
            return false;
        });
    }

    private static LookData readLook(Path root, Path file) throws IOException {
        String fallback = file.getFileName().toString();
        fallback = fallback.substring(0, fallback.length() - LookLibrary.EXTENSION.length());
        LookData look;
        try (InputStream in = Files.newInputStream(file)) {
            look = SceneJson.readLook(in, fallback);
        }
        for (SceneData.LayerItem layer : look.layers) {
            if (layer.lut != null) {
                Path lut = inside(root, layer.lut);
                // Empty marks a missing table, so using the look reports it.
                layer.lut = lut == null ? "" : lut.toString();
            }
        }
        return look;
    }

    // Null if missing or outside the pack.
    private static Path inside(Path root, String path) {
        Path resolved = root.resolve(path).normalize();
        return resolved.startsWith(root) && Files.isRegularFile(resolved, LinkOption.NOFOLLOW_LINKS) ? resolved : null;
    }
}
