package com.kitastudio.ui;

import com.kitastudio.io.LookData;
import com.kitastudio.io.LookLibrary;
import com.kitastudio.io.PackData;
import com.kitastudio.io.PackLibrary;
import com.kitastudio.io.PackWriter;
import com.kitastudio.io.SceneData;
import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.swing.Box;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JFileChooser;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.SwingUtilities;
import javax.swing.filechooser.FileNameExtensionFilter;

/** The Swing window for making or changing a content pack. Swing's thread only; opened from the launcher or studio. */
final class PackMaker {

    /** Asks the studio for the lights it shows; the answer comes back on Swing's thread. */
    interface LightSource {
        void request(Consumer<List<SceneData.LightItem>> onSwingThread);
    }

    private static final Logger LOG = Logger.getLogger(PackMaker.class.getName());
    private static final int CARD_WIDTH = 640;
    private static PackMaker shown;

    private final JFrame frame = new JFrame("Pack maker");
    private final JPanel page = LaunchWindow.verticalPanel(null);
    private final JLabel status = LaunchWindow.label(" ", LaunchStyle.regular(12f), LaunchStyle.muted());
    private final LightSource lights;
    private final Runnable onAdded;
    private final PackLibrary library = PackLibrary.forUser();
    private PackData draft = new PackData();
    private File lastFolder = new File(System.getProperty("user.home"));
    private boolean changed;
    private boolean working;
    private final Runnable themeChange = () -> SwingUtilities.invokeLater(this::retheme);

    private PackMaker(LightSource lights, Runnable onAdded) {
        this.lights = lights;
        this.onAdded = onAdded;
    }

    /**
     * {@code lights} is null in the launcher, which has no scene. {@code onAdded} runs on Swing's thread after a
     * pack was added to the user's packs. A second call brings the open window to the front.
     */
    static void open(LightSource lights, Runnable onAdded) {
        if (shown != null) {
            shown.frame.toFront();
            return;
        }
        shown = new PackMaker(lights, onAdded);
        shown.show();
    }

    private void show() {
        frame.setIconImages(java.util.Arrays.asList(Logo.windowIcons()));
        frame.setDefaultCloseOperation(JFrame.DO_NOTHING_ON_CLOSE);
        frame.addWindowListener(new WindowAdapter() {
            @Override
            public void windowClosing(WindowEvent event) {
                close();
            }
        });
        AppTheme.onChange(themeChange);
        fillFrame();
        frame.setSize(new Dimension(760, 720));
        frame.setLocationRelativeTo(null);
        frame.setVisible(true);
    }

    private void fillFrame() {
        String statusText = status.getText();
        status.setForeground(LaunchStyle.muted());
        JPanel root = new JPanel(new BorderLayout());
        root.setBackground(LaunchStyle.canvas());
        root.add(LaunchWindow.scrolling(page), BorderLayout.CENTER);
        root.add(buildFooter(), BorderLayout.SOUTH);
        frame.setContentPane(root);
        rebuild();
        status.setText(statusText);
    }

    private void retheme() {
        if (!frame.isDisplayable()) {
            return;
        }
        fillFrame();
        frame.revalidate();
        frame.repaint();
    }

    private void close() {
        if (working) {
            status("Wait until the pack is written.");
            return;
        }
        if (changed && !ask("Close without saving?", "Your changes to this pack are not saved yet.")) {
            return;
        }
        AppTheme.removeOnChange(themeChange);
        frame.dispose();
        shown = null;
    }

    private JComponent buildFooter() {
        JPanel footer = new JPanel(new BorderLayout(12, 0));
        footer.setBackground(LaunchStyle.card());
        footer.setBorder(javax.swing.BorderFactory.createEmptyBorder(12, 32, 12, 32));
        footer.add(status, BorderLayout.CENTER);
        JPanel buttons = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        buttons.setOpaque(false);
        PillButton saveFile = new PillButton("Save pack file\u2026", PillButton.Look.SOFT);
        saveFile.addActionListener(event -> saveFile());
        PillButton add = new PillButton("Add to my packs", PillButton.Look.PRIMARY);
        add.addActionListener(event -> addToMyPacks());
        buttons.add(saveFile);
        buttons.add(add);
        footer.add(buttons, BorderLayout.EAST);
        return footer;
    }

    // The whole page is rebuilt after each list change; text edits only update the draft.
    private void rebuild() {
        page.removeAll();
        page.add(LaunchWindow.label("Make a content pack", LaunchStyle.medium(24f), LaunchStyle.ink()));
        page.add(Box.createVerticalStrut(4));
        page.add(hint("Bundle models, backdrops, 3D sets, lighting setups and looks to use again or share. "
                + "Packs hold files only, never programs."));
        page.add(Box.createVerticalStrut(20));
        page.add(buildStartCard());
        page.add(Box.createVerticalStrut(16));
        page.add(buildAboutCard());
        page.add(Box.createVerticalStrut(16));
        page.add(buildItemCard("Models", "glTF, GLB or OBJ. Textures beside the file come along.", draft.models,
                "Add models\u2026", () -> addFiles(draft.models, "3D models (glTF, GLB, OBJ)", "gltf", "glb", "obj")));
        page.add(Box.createVerticalStrut(16));
        page.add(buildItemCard("Backdrops", "JPG or PNG pictures.", draft.backdrops, "Add pictures\u2026",
                () -> addFiles(draft.backdrops, "Pictures (JPG, PNG)", "jpg", "jpeg", "png")));
        page.add(Box.createVerticalStrut(16));
        page.add(buildItemCard("3D sets", "Rooms and places, as glTF, GLB or OBJ.", draft.sets, "Add sets\u2026",
                () -> addFiles(draft.sets, "3D models (glTF, GLB, OBJ)", "gltf", "glb", "obj")));
        page.add(Box.createVerticalStrut(16));
        page.add(buildSetupsCard());
        page.add(Box.createVerticalStrut(16));
        page.add(buildLooksCard());
        page.revalidate();
        page.repaint();
    }

    private JComponent buildStartCard() {
        JPanel card = card("Start from");
        List<PackData> installed = library.list(new ArrayList<>());
        String[] names = new String[installed.size() + 1];
        names[0] = "A new, empty pack";
        for (int i = 0; i < installed.size(); i++) {
            names[i + 1] = "Your pack \u201C" + installed.get(i).name + "\u201D";
        }
        JComboBox<String> choice = new JComboBox<>(names);
        choice.setSelectedIndex(0);
        for (int i = 0; i < installed.size(); i++) {
            if (draft.folder != null && draft.folder.equals(installed.get(i).folder)) {
                choice.setSelectedIndex(i + 1);
            }
        }
        choice.setAlignmentX(Component.LEFT_ALIGNMENT);
        LaunchWindow.fixedHeight(choice);
        choice.addActionListener(event -> {
            int index = choice.getSelectedIndex();
            PackData picked = index == 0 ? new PackData() : installed.get(index - 1);
            if (picked.folder == null ? draft.folder == null && draft.isEmpty() : picked.folder.equals(draft.folder)) {
                return;
            }
            if (changed && !ask("Start over?", "Your changes to this pack are not saved yet.")) {
                rebuild();
                return;
            }
            draft = picked;
            changed = false;
            rebuild();
        });
        card.add(choice);
        card.add(hint("Changing one of your packs and adding it again updates it."));
        return finish(card);
    }

    private JComponent buildAboutCard() {
        JPanel card = card("About the pack");
        card.add(small("Name"));
        card.add(field(draft.name, text -> draft.name = text));
        card.add(Box.createVerticalStrut(8));
        card.add(small("Author (optional)"));
        card.add(field(draft.author, text -> draft.author = text));
        card.add(Box.createVerticalStrut(8));
        card.add(small("Description (optional)"));
        card.add(field(draft.description, text -> draft.description = text));
        return finish(card);
    }

    private JComponent buildItemCard(String title, String help, List<PackData.Item> items, String addText,
                                     Runnable onAdd) {
        JPanel card = card(title);
        card.add(hint(help));
        for (PackData.Item item : items) {
            card.add(row(field(item.name, text -> item.name = text), new File(item.file).getName(),
                    () -> remove(items, item)));
        }
        card.add(Box.createVerticalStrut(6));
        card.add(button(addText, onAdd));
        return finish(card);
    }

    private JComponent buildSetupsCard() {
        JPanel card = card("Lighting setups");
        for (PackData.Setup setup : draft.setups) {
            JPanel fields = new JPanel(new java.awt.GridLayout(1, 2, 6, 0));
            fields.setOpaque(false);
            fields.add(field(setup.name, text -> setup.name = text));
            fields.add(field(setup.description, text -> setup.description = text));
            int count = setup.lights.size();
            card.add(row(fields, count + (count == 1 ? " light" : " lights"), () -> remove(draft.setups, setup)));
        }
        if (lights == null) {
            card.add(hint("Open the pack maker from the studio's Packs page to add the lights you have set up there."));
        } else {
            card.add(hint("Set up the lights in the studio, then add them here. Name on the left, a short "
                    + "description on the right."));
            card.add(Box.createVerticalStrut(6));
            card.add(button("Add the lights in the studio now", this::addStudioLights));
        }
        return finish(card);
    }

    private JComponent buildLooksCard() {
        JPanel card = card("Looks");
        card.add(hint("Effect layers and tone sliders you saved on the studio's Effects tab. LUTs come along."));
        for (LookData look : draft.looks) {
            card.add(row(LaunchWindow.label(look.name, LaunchStyle.regular(13f), LaunchStyle.ink()), "",
                    () -> remove(draft.looks, look)));
        }
        card.add(Box.createVerticalStrut(6));
        card.add(button("Add a saved look\u2026", this::addLook));
        return finish(card);
    }

    private void addFiles(List<PackData.Item> items, String typeName, String... extensions) {
        JFileChooser chooser = new JFileChooser(lastFolder);
        chooser.setMultiSelectionEnabled(true);
        chooser.setFileFilter(new FileNameExtensionFilter(typeName, extensions));
        if (chooser.showOpenDialog(frame) != JFileChooser.APPROVE_OPTION) {
            return;
        }
        for (File file : chooser.getSelectedFiles()) {
            lastFolder = file.getParentFile();
            PackData.Item item = new PackData.Item();
            String name = file.getName();
            item.name = name.contains(".") ? name.substring(0, name.lastIndexOf('.')) : name;
            item.file = file.getAbsolutePath();
            items.add(item);
        }
        edited();
    }

    private void addStudioLights() {
        status("Reading the lights in the studio\u2026");
        lights.request(items -> {
            if (items.isEmpty()) {
                status("The studio has no lights right now.");
                return;
            }
            String name = JOptionPane.showInputDialog(frame, "Name for this lighting setup:", "Lighting setup",
                    JOptionPane.PLAIN_MESSAGE);
            if (name == null || name.isBlank()) {
                status(" ");
                return;
            }
            PackData.Setup setup = new PackData.Setup();
            setup.name = name.strip();
            setup.lights.addAll(items);
            draft.setups.add(setup);
            status("Added the lighting setup \u201C" + setup.name + "\u201D.");
            edited();
        });
    }

    private void addLook() {
        List<LookData> saved = LookLibrary.forUser().list();
        if (saved.isEmpty()) {
            status("No saved looks yet: save one on the studio's Effects tab first.");
            return;
        }
        String[] names = saved.stream().map(look -> look.name).toArray(String[]::new);
        Object picked = JOptionPane.showInputDialog(frame, "Which look?", "Add a saved look",
                JOptionPane.PLAIN_MESSAGE, null, names, names[0]);
        for (LookData look : saved) {
            if (look.name.equals(picked)) {
                draft.looks.add(look);
                edited();
                return;
            }
        }
    }

    private <T> void remove(List<T> list, T item) {
        list.remove(item);
        edited();
    }

    private void edited() {
        changed = true;
        rebuild();
    }

    private void saveFile() {
        if (!ready()) {
            return;
        }
        JFileChooser chooser = new JFileChooser(lastFolder);
        chooser.setDialogTitle("Save the pack");
        chooser.setFileFilter(new FileNameExtensionFilter("Kita Studio packs (.kitapack)", "kitapack"));
        chooser.setSelectedFile(new File(lastFolder, draft.name.strip() + PackLibrary.EXTENSION));
        if (chooser.showSaveDialog(frame) != JFileChooser.APPROVE_OPTION) {
            return;
        }
        File chosen = chooser.getSelectedFile();
        File target = chosen.getName().toLowerCase().endsWith(PackLibrary.EXTENSION) ? chosen
                : new File(chosen.getParentFile(), chosen.getName() + PackLibrary.EXTENSION);
        lastFolder = target.getParentFile();
        PackData pack = copy(draft);
        run("Writing " + target.getName() + "\u2026", () -> {
            PackWriter.write(pack, target);
            return null;
        }, added -> status("Saved " + target.getName() + ". Share it, or add it with Add pack\u2026 in the studio."));
    }

    // Written to a temporary file first: the pack being changed may be the installed one it reads from.
    private void addToMyPacks() {
        if (!ready()) {
            return;
        }
        PackData pack = copy(draft);
        run("Adding \u201C" + pack.name.strip() + "\u201D to your packs\u2026", () -> {
            File temporary = Files.createTempFile("kita-pack-", PackLibrary.EXTENSION).toFile();
            try {
                PackWriter.write(pack, temporary);
                return library.install(temporary);
            } finally {
                Files.deleteIfExists(temporary.toPath());
            }
        }, added -> {
            // Its files now live in the installed pack's folder.
            draft = added;
            rebuild();
            status("Added \u201C" + added.name + "\u201D to your packs.");
            onAdded.run();
        });
    }

    private interface Job {
        PackData run() throws IOException;
    }

    // Copying big models takes a while, so it runs on its own thread and reports back on Swing's.
    private void run(String message, Job job, Consumer<PackData> onDone) {
        working = true;
        status(message);
        Thread worker = new Thread(() -> {
            PackData result = null;
            IOException failure = null;
            try {
                result = job.run();
            } catch (IOException e) {
                failure = e;
            }
            PackData done = result;
            IOException error = failure;
            SwingUtilities.invokeLater(() -> {
                working = false;
                if (error != null) {
                    LOG.log(Level.WARNING, "Could not write the pack", error);
                    status(" ");
                    JOptionPane.showMessageDialog(frame, error.getMessage(), "Could not write the pack",
                            JOptionPane.ERROR_MESSAGE);
                    return;
                }
                changed = false;
                onDone.accept(done);
            });
        }, "PackMaker");
        worker.start();
    }

    private boolean ready() {
        if (working) {
            status("Wait until the pack is written.");
            return false;
        }
        if (draft.name == null || draft.name.isBlank()) {
            JOptionPane.showMessageDialog(frame, "Give the pack a name first.", "Pack maker",
                    JOptionPane.WARNING_MESSAGE);
            return false;
        }
        if (draft.isEmpty()) {
            JOptionPane.showMessageDialog(frame, "Add at least one model, backdrop, set, lighting setup or look.",
                    "Pack maker", JOptionPane.WARNING_MESSAGE);
            return false;
        }
        return true;
    }

    // The writer runs on another thread; the user may keep typing meanwhile.
    private static PackData copy(PackData pack) {
        PackData copy = new PackData();
        copy.name = pack.name;
        copy.author = pack.author;
        copy.description = pack.description;
        copyItems(pack.models, copy.models);
        copyItems(pack.backdrops, copy.backdrops);
        copyItems(pack.sets, copy.sets);
        for (PackData.Setup setup : pack.setups) {
            PackData.Setup setupCopy = new PackData.Setup();
            setupCopy.name = setup.name;
            setupCopy.description = setup.description;
            setupCopy.lights.addAll(setup.lights);
            copy.setups.add(setupCopy);
        }
        copy.looks.addAll(pack.looks);
        return copy;
    }

    private static void copyItems(List<PackData.Item> from, List<PackData.Item> to) {
        for (PackData.Item item : from) {
            PackData.Item itemCopy = new PackData.Item();
            itemCopy.name = item.name;
            itemCopy.file = item.file;
            to.add(itemCopy);
        }
    }

    private boolean ask(String title, String question) {
        return JOptionPane.showConfirmDialog(frame, question + " Continue anyway?", title,
                JOptionPane.OK_CANCEL_OPTION, JOptionPane.WARNING_MESSAGE) == JOptionPane.OK_OPTION;
    }

    private void status(String message) {
        status.setText(message);
    }

    private JComponent row(JComponent main, String note, Runnable onRemove) {
        JPanel row = new JPanel(new BorderLayout(8, 0));
        row.setOpaque(false);
        row.setAlignmentX(Component.LEFT_ALIGNMENT);
        row.setBorder(javax.swing.BorderFactory.createEmptyBorder(3, 0, 3, 0));
        row.add(main, BorderLayout.CENTER);
        JPanel right = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        right.setOpaque(false);
        if (!note.isEmpty()) {
            right.add(LaunchWindow.label(note, LaunchStyle.regular(12f), LaunchStyle.muted()));
        }
        PillButton remove = new PillButton("Remove", PillButton.Look.QUIET);
        remove.addActionListener(event -> onRemove.run());
        right.add(remove);
        row.add(right, BorderLayout.EAST);
        return LaunchWindow.fixedHeight(row);
    }

    // Updates the draft as the user types, without rebuilding (which would lose the caret).
    private JComponent field(String start, Consumer<String> onText) {
        boolean[] started = {false};
        return LaunchWindow.textField(start == null ? "" : start, text -> {
            onText.accept(text);
            if (started[0]) {
                changed = true;
            }
            started[0] = true;
        });
    }

    private static JPanel card(String title) {
        JPanel card = LaunchWindow.verticalPanel(LaunchStyle.card());
        card.add(LaunchWindow.label(title, LaunchStyle.medium(13f), LaunchStyle.ink()));
        card.add(Box.createVerticalStrut(4));
        return card;
    }

    private static JComponent finish(JPanel card) {
        card.setMaximumSize(new Dimension(CARD_WIDTH, card.getPreferredSize().height));
        return card;
    }

    private static JLabel hint(String text) {
        // HTML so long hints wrap inside the card.
        return LaunchWindow.label("<html><body style='width: " + (CARD_WIDTH - 60) + "px'>" + escape(text)
                + "</body></html>", LaunchStyle.regular(12f), LaunchStyle.muted());
    }

    private static JLabel small(String text) {
        return LaunchWindow.label(text, LaunchStyle.regular(12f), LaunchStyle.muted());
    }

    private static PillButton button(String text, Runnable onClick) {
        PillButton button = new PillButton(text, PillButton.Look.SOFT);
        button.setAlignmentX(Component.LEFT_ALIGNMENT);
        button.addActionListener(event -> onClick.run());
        return button;
    }

    private static String escape(String text) {
        return text.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
    }
}
