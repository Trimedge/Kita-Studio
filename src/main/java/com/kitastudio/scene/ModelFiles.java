package com.kitastudio.scene;

import com.jme3.asset.AssetManager;
import com.jme3.asset.plugins.FileLocator;
import com.jme3.scene.Spatial;
import java.io.File;
import java.io.IOException;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;

/** Loads glTF, GLB and OBJ files from anywhere on the user's disk, for props and imported sets. */
final class ModelFiles {

    // Disk roots ("/" on Linux and macOS, "C:\" and so on on Windows) each asset manager may read from. Kept per
    // asset manager: closing the studio and opening it again from the launch window brings a new one.
    private static final Map<AssetManager, Set<Path>> REGISTERED_ROOTS = new WeakHashMap<>();

    private ModelFiles() {
    }

    /** Loads {@code file}; textures beside it are found too, because the loader looks them up relative to it. */
    static Spatial load(AssetManager assetManager, File file) throws IOException {
        Path path = file.toPath().toAbsolutePath();
        Path root = path.getRoot();
        // Let the asset manager read anywhere on this disk. The asset's name is then its full path,
        // so two different files that are both called "model.glb" never get mixed up.
        synchronized (REGISTERED_ROOTS) {
            if (REGISTERED_ROOTS.computeIfAbsent(assetManager, manager -> new HashSet<>()).add(root)) {
                assetManager.registerLocator(root.toString(), FileLocator.class);
            }
        }
        String assetName = root.relativize(path).toString().replace(File.separatorChar, '/');
        try {
            return assetManager.loadModel(assetName);
        } catch (RuntimeException e) {
            // A file from the user's disk can be broken in many ways, and each loader fails differently;
            // whatever the reason, report it instead of crashing the studio. The engine logs the details.
            throw new IOException("Could not read " + file.getName() + " as a 3D model", e);
        }
    }
}
