package com.kitastudio.ui;

import com.jme3.app.Application;
import com.kitastudio.io.SceneFile;
import java.io.File;
import java.util.function.Consumer;
import javax.swing.JFileChooser;
import javax.swing.SwingUtilities;
import javax.swing.filechooser.FileNameExtensionFilter;

/**
 * Open and save windows for files. They are Swing windows, so they run on Swing's thread,
 * and the chosen file is handed back to the engine thread with app.enqueue (AGENTS.md rule 4).
 */
class FileDialogs {

    private final Application app;
    private File lastFolder = new File(System.getProperty("user.home"));

    FileDialogs(Application app) {
        this.app = app;
    }

    /** Lets the user pick a JPG or PNG; {@code onChosen} runs on the engine thread. */
    void openImage(Consumer<File> onChosen) {
        SwingUtilities.invokeLater(() -> {
            JFileChooser chooser = new JFileChooser(lastFolder);
            chooser.setDialogTitle("Choose a background image");
            chooser.setFileFilter(new FileNameExtensionFilter("Images (JPG, PNG)", "jpg", "jpeg", "png"));
            if (chooser.showOpenDialog(null) == JFileChooser.APPROVE_OPTION) {
                handBack(chooser.getSelectedFile(), onChosen);
            }
        });
    }

    /** Lets the user pick a 3D model (glTF, GLB or OBJ); {@code onChosen} runs on the engine thread. */
    void openModel(Consumer<File> onChosen) {
        SwingUtilities.invokeLater(() -> {
            JFileChooser chooser = new JFileChooser(lastFolder);
            chooser.setDialogTitle("Import a 3D model");
            chooser.setFileFilter(new FileNameExtensionFilter("3D models (glTF, GLB, OBJ)", "gltf", "glb", "obj"));
            if (chooser.showOpenDialog(null) == JFileChooser.APPROVE_OPTION) {
                handBack(chooser.getSelectedFile(), onChosen);
            }
        });
    }

    /**
     * Lets the user pick where to save the photo; ending the name with .jpg saves a JPG, anything else
     * a PNG. {@code onChosen} runs on the engine thread.
     */
    void savePhoto(Consumer<File> onChosen) {
        SwingUtilities.invokeLater(() -> {
            JFileChooser chooser = new JFileChooser(lastFolder);
            chooser.setDialogTitle("Export picture (.png or .jpg)");
            chooser.setFileFilter(new FileNameExtensionFilter("Pictures (PNG, JPG)", "png", "jpg", "jpeg"));
            chooser.setSelectedFile(new File(lastFolder, "kita-studio.png"));
            if (chooser.showSaveDialog(null) == JFileChooser.APPROVE_OPTION) {
                handBack(withPictureExtension(chooser.getSelectedFile()), onChosen);
            }
        });
    }

    /** Lets the user pick a saved scene; {@code onChosen} runs on the engine thread. */
    void openScene(Consumer<File> onChosen) {
        SwingUtilities.invokeLater(() -> {
            JFileChooser chooser = new JFileChooser(lastFolder);
            chooser.setDialogTitle("Open a scene");
            chooser.setFileFilter(new FileNameExtensionFilter("Kita Studio scenes (.kita.json)", "json"));
            if (chooser.showOpenDialog(null) == JFileChooser.APPROVE_OPTION) {
                handBack(chooser.getSelectedFile(), onChosen);
            }
        });
    }

    /** Lets the user pick where to save the scene; {@code onChosen} runs on the engine thread. */
    void saveScene(Consumer<File> onChosen) {
        SwingUtilities.invokeLater(() -> {
            JFileChooser chooser = new JFileChooser(lastFolder);
            chooser.setDialogTitle("Save the scene");
            chooser.setFileFilter(new FileNameExtensionFilter("Kita Studio scenes (.kita.json)", "json"));
            chooser.setSelectedFile(new File(lastFolder, "my-scene" + SceneFile.EXTENSION));
            if (chooser.showSaveDialog(null) == JFileChooser.APPROVE_OPTION) {
                File file = chooser.getSelectedFile();
                if (!file.getName().toLowerCase().endsWith(".json")) {
                    file = new File(file.getParentFile(), file.getName() + SceneFile.EXTENSION);
                }
                handBack(file, onChosen);
            }
        });
    }

    private void handBack(File file, Consumer<File> onChosen) {
        lastFolder = file.getParentFile();
        app.enqueue(() -> onChosen.accept(file));
    }

    private static File withPictureExtension(File file) {
        if (file.getName().toLowerCase().matches(".*\\.(png|jpe?g)")) {
            return file;
        }
        return new File(file.getParentFile(), file.getName() + ".png");
    }
}
