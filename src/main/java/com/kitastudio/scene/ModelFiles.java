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

    // Per asset manager: reopening the studio from the launch window brings a new one.
    private static final Map<AssetManager, Set<Path>> REGISTERED_ROOTS = new WeakHashMap<>();

    private ModelFiles() {
    }

    /** Loads {@code file}; textures beside it are found too, because the loader looks them up relative to it. */
    static Spatial load(AssetManager assetManager, File file) throws IOException {
        Path path = file.toPath().toAbsolutePath();
        Path root = path.getRoot();
        // Full-path asset names keep two files both called "model.glb" apart.
        synchronized (REGISTERED_ROOTS) {
            if (REGISTERED_ROOTS.computeIfAbsent(assetManager, manager -> new HashSet<>()).add(root)) {
                assetManager.registerLocator(root.toString(), FileLocator.class);
            }
        }
        String assetName = root.relativize(path).toString().replace(File.separatorChar, '/');
        try {
            return assetManager.loadModel(assetName);
        } catch (RuntimeException e) {
            // Each loader fails differently on broken files; report instead of crashing.
            throw new IOException("Could not read " + file.getName() + " as a 3D model", e);
        }
    }
}
