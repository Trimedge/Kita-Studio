package com.kitastudio.ui;

import com.jme3.app.Application;
import com.kitastudio.io.PictureFormat;
import com.kitastudio.io.PackLibrary;
import java.awt.Dimension;
import com.kitastudio.io.SceneFile;
import java.io.File;
import java.util.function.Consumer;
import java.util.function.UnaryOperator;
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

    void openLut(Consumer<File> onChosen) {
        open("Import a LUT", "3D LUTs (.cube)", onChosen, "cube");
    }

    void openPack(Consumer<File> onChosen) {
        open("Add a content pack", "Kita Studio packs (.kitapack, .zip)", onChosen,
                PackLibrary.EXTENSION.substring(1), "zip");
    }

    void openScene(Consumer<File> onChosen) {
        open("Open a scene", "Kita Studio scenes (.kitas)", onChosen, SCENE_TYPE);
    }

    void savePhoto(String title, PictureFormat format, Consumer<File> onChosen) {
        save(title, "Pictures (" + format.getDisplayName() + ")", "kita-studio." + format.getExtension(),
                format::withExtension, onChosen, format.getExtensions());
    }

    void saveScene(Consumer<File> onChosen) {
        save("Save the scene", "Kita Studio scenes (.kitas)", "my-scene" + SceneFile.EXTENSION,
                file -> withExtension(file, SCENE_TYPE), onChosen, SCENE_TYPE);
    }

    void savePlan(Consumer<File> onChosen) {
        PictureFormat png = PictureFormat.PNG;
        save("Export the studio plan", "Pictures (" + png.getDisplayName() + ")", "studio-plan." + png.getExtension(),
                png::withExtension, onChosen, png.getExtensions());
    }

    private void open(String title, String typeName, Consumer<File> onChosen, String... extensions) {
        SwingUtilities.invokeLater(() -> {
            JFileChooser chooser = chooser(title, typeName, extensions);
            if (chooser.showOpenDialog(null) == JFileChooser.APPROVE_OPTION) {
                handBack(chooser.getSelectedFile(), onChosen);
            }
        });
    }

    // {@code fixName} gives the typed name the right extension.
    private void save(String title, String typeName, String suggestedName, UnaryOperator<File> fixName,
                      Consumer<File> onChosen, String... extensions) {
        SwingUtilities.invokeLater(() -> {
            JFileChooser chooser = chooser(title, typeName, extensions);
            chooser.setSelectedFile(new File(lastFolder, suggestedName));
            if (chooser.showSaveDialog(null) == JFileChooser.APPROVE_OPTION) {
                handBack(fixName.apply(chooser.getSelectedFile()), onChosen);
            }
        });
    }

    private JFileChooser chooser(String title, String typeName, String... extensions) {
        JFileChooser chooser = new JFileChooser(lastFolder);
        chooser.setDialogTitle(title);
        chooser.setPreferredSize(new Dimension(720, 460));
        chooser.setFileFilter(new FileNameExtensionFilter(typeName, extensions));
        return chooser;
    }

    private void handBack(File file, Consumer<File> onChosen) {
        lastFolder = file.getParentFile();
        app.enqueue(() -> onChosen.accept(file));
    }

    private static File withExtension(File file, String extension) {
        if (file.getName().toLowerCase().endsWith("." + extension)) {
            return file;
        }
        return new File(file.getParentFile(), file.getName() + "." + extension);
    }
}
