package com.kitastudio.ui;

import com.jme3.system.AppSettings;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.DisplayMode;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.GraphicsEnvironment;
import java.awt.GridLayout;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;
import java.util.function.IntConsumer;
import java.util.prefs.BackingStoreException;
import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JComponent;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.SwingUtilities;

/**
 * The window shown before the studio opens, in place of the engine's own settings dialog.
 * On the left: recent scenes (saving scenes comes in a later version, so this is empty for now).
 * On the right: window size, full screen and vertical sync. The choices are remembered for next time.
 *
 * It runs before the engine starts, so it can be plain Swing without worrying about the engine's thread.
 */
public final class LaunchWindow {

    // Where the choices are stored between runs (Java Preferences, handled by the engine's AppSettings).
    private static final String PREFERENCES_KEY = "KitaStudio";
    // The sidebar and a usable 3D view need at least 1280 x 720.
    private static final int[][] WINDOW_SIZES = {{1280, 720}, {1600, 900}, {1920, 1080}, {2560, 1440}};

    private final CompletableFuture<AppSettings> result;
    private final AppSettings settings;
    private final List<int[]> sizes;
    private final JFrame frame = new JFrame("Kita Studio");

    private LaunchWindow(CompletableFuture<AppSettings> result) {
        this.result = result;
        this.settings = loadSettings();
        this.sizes = sizesThatFit();
        build();
    }

    /**
     * Shows the launch window and waits until the user opens the studio or closes the window.
     * Call this from the program's main thread, not from Swing's.
     *
     * @return the chosen settings, or null if the user quit
     */
    public static AppSettings choose() throws InterruptedException {
        // Smooth text in Swing on every system; must be set before the first window appears.
        System.setProperty("awt.useSystemAAFontSettings", "on");
        CompletableFuture<AppSettings> result = new CompletableFuture<>();
        SwingUtilities.invokeLater(() -> new LaunchWindow(result).show());
        try {
            return result.get();
        } catch (ExecutionException e) {
            throw new IllegalStateException("The launch window failed", e.getCause());
        }
    }

    private void show() {
        frame.pack();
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
        frame.setResizable(false);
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
        column.add(label("Kita Studio", LaunchStyle.medium(26f), LaunchStyle.INK));
        column.add(label("Virtual photo studio", LaunchStyle.regular(14f), LaunchStyle.MUTED));
        column.add(Box.createVerticalStrut(24));

        JPanel recent = verticalPanel(LaunchStyle.CARD);
        recent.add(label("Recent scenes", LaunchStyle.medium(15f), LaunchStyle.INK));
        recent.add(Box.createVerticalStrut(14));
        recent.add(label("No saved scenes yet", LaunchStyle.regular(13f), LaunchStyle.INK));
        recent.add(label("Saving and reopening scenes", LaunchStyle.regular(12f), LaunchStyle.MUTED));
        recent.add(label("comes in a later version.", LaunchStyle.regular(12f), LaunchStyle.MUTED));
        recent.add(Box.createVerticalStrut(14));
        PillButton open = new PillButton("Open scene\u2026", PillButton.Look.SOFT);
        // Nothing can be saved yet, so there is nothing to open.
        open.setEnabled(false);
        recent.add(open);
        column.add(recent);
        return column;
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
        open.addActionListener(event -> openStudio());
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

    private void openStudio() {
        try {
            settings.save(PREFERENCES_KEY);
        } catch (BackingStoreException e) {
            // Not being able to remember the choices is no reason to stop the user from working.
            System.err.println("Could not save launch settings: " + e.getMessage());
        }
        frame.dispose();
        result.complete(settings);
    }

    // Starts from the engine's defaults, then the choices from last time, then the studio's fixed settings.
    private static AppSettings loadSettings() {
        AppSettings loaded = new AppSettings(true);
        loaded.setResolution(1280, 720);
        loaded.setVSync(true);
        try {
            loaded.load(PREFERENCES_KEY);
        } catch (BackingStoreException e) {
            System.err.println("Could not read launch settings: " + e.getMessage());
        }
        loaded.setTitle("Kita Studio");
        // On Linux Wayland desktops, run the window through XWayland, where keyboard focus and mouse-look
        // are more reliable. Has no effect on Windows or macOS.
        loaded.setX11PlatformPreferred(true);
        return loaded;
    }

    // Only offer sizes that fit on this screen; 1280 x 720 is always offered as the minimum.
    private static List<int[]> sizesThatFit() {
        DisplayMode screen = GraphicsEnvironment.getLocalGraphicsEnvironment()
                .getDefaultScreenDevice().getDisplayMode();
        List<int[]> fitting = new ArrayList<>();
        for (int[] size : WINDOW_SIZES) {
            if (fitting.isEmpty() || (size[0] <= screen.getWidth() && size[1] <= screen.getHeight())) {
                fitting.add(size);
            }
        }
        return fitting;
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
