package com.kitastudio.ui;

import com.jme3.app.Application;
import java.awt.Dimension;
import com.kitastudio.io.SceneFile;
import java.io.File;
import java.util.function.Consumer;
import javax.swing.JFileChooser;
import javax.swing.SwingUtilities;
import javax.swing.filechooser.FileNameExtensionFilter;

/** Swing open/save windows: they run on Swing's thread and hand the chosen file back with app.enqueue. */
class FileDialogs {

    private static final String SCENE_TYPE = SceneFile.EXTENSION.substring(1);

    private final Application app;
    private File lastFolder = new File(System.getProperty("user.home"));

    FileDialogs(Application app) {
        this.app = app;
        // The launch window usually sets the look already; this covers starting the studio without it.
        SwingUtilities.invokeLater(SwingLook::install);
    }

    void openImage(Consumer<File> onChosen) {
        open("Choose a background image", "Images (JPG, PNG)", onChosen, "jpg", "jpeg", "png");
    }

    void openModel(Consumer<File> onChosen) {
        open("Import a 3D model", "3D models (glTF, GLB, OBJ)", onChosen, "gltf", "glb", "obj");
    }

    void openScene(Consumer<File> onChosen) {
        open("Open a scene", "Kita Studio scenes (.kitas)", onChosen, SCENE_TYPE);
    }

    /** A name ending in .jpg saves a JPG, anything else a PNG. */
    void savePhoto(Consumer<File> onChosen) {
        save("Export picture", "Pictures (PNG, JPG)", "kita-studio.png", onChosen, "png", "jpg", "jpeg");
    }

    void saveScene(Consumer<File> onChosen) {
        save("Save the scene", "Kita Studio scenes (.kitas)", "my-scene" + SceneFile.EXTENSION, onChosen, SCENE_TYPE);
    }

    private void open(String title, String typeName, Consumer<File> onChosen, String... extensions) {
        SwingUtilities.invokeLater(() -> {
            JFileChooser chooser = chooser(title, typeName, extensions);
            if (chooser.showOpenDialog(null) == JFileChooser.APPROVE_OPTION) {
                handBack(chooser.getSelectedFile(), onChosen);
            }
        });
    }

    // {@code extensions[0]} is added when the typed name ends with none of the accepted ones.
    private void save(String title, String typeName, String suggestedName, Consumer<File> onChosen,
                      String... extensions) {
        SwingUtilities.invokeLater(() -> {
            JFileChooser chooser = chooser(title, typeName, extensions);
            chooser.setSelectedFile(new File(lastFolder, suggestedName));
            if (chooser.showSaveDialog(null) == JFileChooser.APPROVE_OPTION) {
                handBack(withExtension(chooser.getSelectedFile(), extensions), onChosen);
            }
        });
    }

    private JFileChooser chooser(String title, String typeName, String... extensions) {
        JFileChooser chooser = new JFileChooser(lastFolder);
        chooser.setDialogTitle(title);
        // Roomier than Swing's default, so more files show without scrolling.
        chooser.setPreferredSize(new Dimension(720, 460));
        chooser.setFileFilter(new FileNameExtensionFilter(typeName, extensions));
        return chooser;
    }

    private void handBack(File file, Consumer<File> onChosen) {
        lastFolder = file.getParentFile();
        app.enqueue(() -> onChosen.accept(file));
    }

    private static File withExtension(File file, String... extensions) {
        String name = file.getName().toLowerCase();
        for (String extension : extensions) {
            if (name.endsWith("." + extension)) {
                return file;
            }
        }
        return new File(file.getParentFile(), file.getName() + "." + extensions[0]);
    }
}
