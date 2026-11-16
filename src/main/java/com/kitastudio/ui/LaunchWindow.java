package com.kitastudio.ui;

import com.jme3.system.AppSettings;
import com.kitastudio.camera.Quality;
import com.kitastudio.io.SceneFile;
import com.kitastudio.io.SettingsStore;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.GridLayout;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.awt.image.BufferedImage;
import java.io.File;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;
import java.util.function.IntConsumer;
import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.ImageIcon;
import javax.swing.JComponent;
import javax.swing.JFileChooser;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.SwingUtilities;
import javax.swing.filechooser.FileNameExtensionFilter;

/**
 * The window shown before the studio opens, in place of the engine's own settings dialog.
 * On the left: recent scenes (saving scenes comes in a later version, so this is empty for now).
 * On the right: window size, full screen, vertical sync and quality. The choices are remembered for next
 * time, and can also be changed later in the studio's Settings dock. The window can be resized.
 *
 * It runs before the engine starts, so it can be plain Swing without worrying about the engine's thread.
 */
public final class LaunchWindow {

    // Small enough for a laptop screen; the settings card stretches when the window grows.
    private static final Dimension MINIMUM_SIZE = new Dimension(680, 560);
    // Width of the scene previews in the recent list, in pixels.
    private static final int THUMBNAIL_WIDTH = 72;

    /** What the user chose: the window settings, and a scene to open (or null for a fresh studio). */
    public record Launch(AppSettings settings, File scene) {
    }

    private final CompletableFuture<Launch> result;
    private final AppSettings settings;
    private final List<int[]> sizes;
    private final JFrame frame = new JFrame("Kita Studio");

    private LaunchWindow(CompletableFuture<Launch> result) {
        this.result = result;
        this.settings = SettingsStore.load();
        this.sizes = SettingsStore.windowSizesThatFit();
        build();
    }

    /**
     * Shows the launch window and waits until the user opens the studio or closes the window.
     * Call this from the program's main thread, not from Swing's.
     *
     * @return the chosen settings and scene, or null if the user quit
     */
    public static Launch choose() throws InterruptedException {
        // Smooth text in Swing on every system; must be set before the first window appears.
        System.setProperty("awt.useSystemAAFontSettings", "on");
        CompletableFuture<Launch> result = new CompletableFuture<>();
        SwingUtilities.invokeLater(() -> new LaunchWindow(result).show());
        try {
            return result.get();
        } catch (ExecutionException e) {
            throw new IllegalStateException("The launch window failed", e.getCause());
        }
    }

    private void show() {
        frame.pack();
        frame.setMinimumSize(MINIMUM_SIZE);
        frame.setSize(Math.max(frame.getWidth(), MINIMUM_SIZE.width), Math.max(frame.getHeight(), MINIMUM_SIZE.height));
        frame.setLocationRelativeTo(null);
        frame.setVisible(true);
    }

    // ----- Building the window -----

    private void build() {
        JPanel root = new JPanel(new BorderLayout(24, 0));
        root.setBackground(LaunchStyle.CANVAS);
        root.setBorder(BorderFactory.createEmptyBorder(28, 28, 24, 28));
        root.add(buildLeftColumn(), BorderLayout.WEST);
        root.add(buildSettingsCard(), BorderLayout.CENTER);
        root.add(buildButtonBar(), BorderLayout.SOUTH);

        frame.setContentPane(root);
        // The left column keeps its width; the settings card in the middle takes the extra room.
        frame.setResizable(true);
        frame.setIconImages(java.util.Arrays.asList(Logo.windowIcons()));
        // Closing the window means "quit", not "open the studio".
        frame.setDefaultCloseOperation(JFrame.DISPOSE_ON_CLOSE);
        frame.addWindowListener(new WindowAdapter() {
            @Override
            public void windowClosing(WindowEvent event) {
                result.complete(null);
            }
        });
    }

    private JComponent buildLeftColumn() {
        JPanel column = verticalPanel(null);
        JLabel title = label("Kita Studio", LaunchStyle.medium(26f), LaunchStyle.INK);
        title.setIcon(new ImageIcon(Logo.at(36)));
        title.setIconTextGap(12);
        column.add(title);
        column.add(label("Virtual photo studio", LaunchStyle.regular(14f), LaunchStyle.MUTED));
        column.add(Box.createVerticalStrut(24));

        JPanel recent = verticalPanel(LaunchStyle.CARD);
        recent.add(label("Recent scenes", LaunchStyle.medium(15f), LaunchStyle.INK));
        recent.add(Box.createVerticalStrut(10));
        List<File> scenes = SettingsStore.recentScenes();
        if (scenes.isEmpty()) {
            recent.add(label("No saved scenes yet", LaunchStyle.regular(13f), LaunchStyle.INK));
            recent.add(label("Save one in the studio's top bar.", LaunchStyle.regular(12f), LaunchStyle.MUTED));
        }
        for (File scene : scenes) {
            recent.add(recentRow(scene));
            recent.add(Box.createVerticalStrut(6));
        }
        recent.add(Box.createVerticalStrut(8));
        PillButton browse = new PillButton("Open scene\u2026", PillButton.Look.QUIET);
        browse.setAlignmentX(Component.LEFT_ALIGNMENT);
        browse.addActionListener(event -> browseForScene());
        recent.add(browse);
        column.add(recent);
        return column;
    }

    // One recent scene: its preview picture and its name; either opens the studio straight into it.
    private JComponent recentRow(File scene) {
        JPanel row = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        row.setOpaque(false);
        row.setAlignmentX(Component.LEFT_ALIGNMENT);
        BufferedImage preview = SceneFile.readThumbnail(scene);
        if (preview != null) {
            int height = Math.max(1, preview.getHeight() * THUMBNAIL_WIDTH / preview.getWidth());
            JLabel picture = new JLabel(new ImageIcon(
                    preview.getScaledInstance(THUMBNAIL_WIDTH, height, java.awt.Image.SCALE_SMOOTH)));
            row.add(picture);
        }
        PillButton open = new PillButton(scene.getName().replace(SceneFile.EXTENSION, ""), PillButton.Look.SOFT);
        open.addActionListener(event -> openStudio(scene));
        row.add(open);
        row.setMaximumSize(new Dimension(Integer.MAX_VALUE, row.getPreferredSize().height));
        return row;
    }

    // Lets the user pick any saved scene file to open the studio with.
    private void browseForScene() {
        JFileChooser chooser = new JFileChooser();
        chooser.setDialogTitle("Open a scene");
        chooser.setFileFilter(new FileNameExtensionFilter("Kita Studio scenes (.kitas)", "kitas"));
        if (chooser.showOpenDialog(frame) == JFileChooser.APPROVE_OPTION) {
            openStudio(chooser.getSelectedFile());
        }
    }

    private JComponent buildSettingsCard() {
        JPanel card = verticalPanel(LaunchStyle.CARD);
        card.add(label("Settings", LaunchStyle.medium(15f), LaunchStyle.INK));
        card.add(Box.createVerticalStrut(14));

        card.add(label("Window size", LaunchStyle.medium(13f), LaunchStyle.INK));
        String[] sizeNames = new String[sizes.size()];
        for (int i = 0; i < sizes.size(); i++) {
            sizeNames[i] = sizes.get(i)[0] + " \u00D7 " + sizes.get(i)[1];
        }
        card.add(options(sizeNames, savedSizeIndex(), 2,
                index -> settings.setResolution(sizes.get(index)[0], sizes.get(index)[1])));
        card.add(Box.createVerticalStrut(14));

        card.add(label("Display", LaunchStyle.medium(13f), LaunchStyle.INK));
        card.add(options(new String[] {"Window", "Full screen"}, settings.isFullscreen() ? 1 : 0, 2,
                index -> settings.setFullscreen(index == 1)));
        card.add(Box.createVerticalStrut(14));

        card.add(label("Vertical sync", LaunchStyle.medium(13f), LaunchStyle.INK));
        card.add(options(new String[] {"On", "Off"}, settings.isVSync() ? 0 : 1, 2,
                index -> settings.setVSync(index == 0)));
        card.add(label("On stops tearing; off can feel smoother on fast screens.",
                LaunchStyle.regular(12f), LaunchStyle.MUTED));
        card.add(Box.createVerticalStrut(14));

        card.add(label("Quality", LaunchStyle.medium(13f), LaunchStyle.INK));
        Quality[] qualities = Quality.values();
        String[] qualityNames = new String[qualities.length];
        for (int i = 0; i < qualities.length; i++) {
            qualityNames[i] = qualities[i].getDisplayName();
        }
        card.add(options(qualityNames, Quality.readFrom(settings).ordinal(), qualities.length,
                index -> qualities[index].writeTo(settings)));
        card.add(label("Shadow detail and edge smoothing. Low suits laptops; exports always use High.",
                LaunchStyle.regular(12f), LaunchStyle.MUTED));
        return card;
    }

    private JComponent buildButtonBar() {
        JPanel bar = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        bar.setOpaque(false);
        bar.setBorder(BorderFactory.createEmptyBorder(20, 0, 0, 0));

        PillButton quit = new PillButton("Quit", PillButton.Look.QUIET);
        quit.addActionListener(event -> {
            frame.dispose();
            result.complete(null);
        });
        PillButton open = new PillButton("Open studio  \u2192", PillButton.Look.PRIMARY);
        open.addActionListener(event -> openStudio(null));
        bar.add(quit);
        bar.add(open);
        // Pressing Enter opens the studio.
        frame.getRootPane().setDefaultButton(open);
        return bar;
    }

    // A group of buttons where exactly one is picked, shown in purple; columns sets how many per row.
    private static JComponent options(String[] names, int picked, int columns, IntConsumer onPick) {
        JPanel group = new JPanel(new GridLayout(0, columns, 6, 6));
        group.setOpaque(false);
        group.setBorder(BorderFactory.createEmptyBorder(6, 0, 4, 0));
        group.setAlignmentX(Component.LEFT_ALIGNMENT);
        List<PillButton> buttons = new ArrayList<>();
        for (int i = 0; i < names.length; i++) {
            PillButton button = new PillButton(names[i], i == picked ? PillButton.Look.CHOSEN : PillButton.Look.SOFT);
            int index = i;
            button.addActionListener(event -> {
                for (int j = 0; j < buttons.size(); j++) {
                    buttons.get(j).setLook(j == index ? PillButton.Look.CHOSEN : PillButton.Look.SOFT);
                }
                onPick.accept(index);
            });
            buttons.add(button);
            group.add(button);
        }
        onPick.accept(picked);
        return group;
    }

    // A column of components; with a colour it becomes a rounded card.
    private static JPanel verticalPanel(Color cardColour) {
        JPanel panel = cardColour == null ? new JPanel() : new RoundedPanel(null, cardColour);
        panel.setLayout(new BoxLayout(panel, BoxLayout.Y_AXIS));
        panel.setOpaque(false);
        panel.setAlignmentX(Component.LEFT_ALIGNMENT);
        return panel;
    }

    private static JLabel label(String text, Font font, Color colour) {
        JLabel label = new JLabel(text);
        label.setFont(font);
        label.setForeground(colour);
        label.setAlignmentX(Component.LEFT_ALIGNMENT);
        return label;
    }

    // ----- Settings -----

    // Opens the studio, with {@code scene} loaded, or fresh when it is null.
    private void openStudio(File scene) {
        SettingsStore.save(settings);
        frame.dispose();
        result.complete(new Launch(settings, scene));
    }

    private int savedSizeIndex() {
        for (int i = 0; i < sizes.size(); i++) {
            if (sizes.get(i)[0] == settings.getWidth() && sizes.get(i)[1] == settings.getHeight()) {
                return i;
            }
        }
        return 0;
    }
}
