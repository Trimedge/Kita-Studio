package com.kitastudio.ui;

import com.jme3.system.AppSettings;
import com.jme3.system.JmeVersion;
import com.kitastudio.AppInfo;
import com.kitastudio.camera.AspectRatio;
import com.kitastudio.camera.Quality;
import com.kitastudio.io.SceneFile;
import com.kitastudio.io.SettingsStore;
import java.awt.BasicStroke;
import java.awt.BorderLayout;
import java.awt.CardLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Desktop;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.GridLayout;
import java.awt.RenderingHints;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.awt.image.BufferedImage;
import java.io.File;
import java.net.URI;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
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
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JSpinner;
import javax.swing.SpinnerNumberModel;
import javax.swing.SwingUtilities;
import javax.swing.filechooser.FileNameExtensionFilter;

/** The Swing launch window shown before the engine starts, so engine-thread rules do not apply here. */
public final class LaunchWindow {

    // Wide enough for a row of five shape tiles next to the sidebar.
    private static final Dimension MINIMUM_SIZE = new Dimension(980, 640);
    private static final int SIDEBAR_WIDTH = 200;
    // Picture areas of the tiles, in pixels.
    private static final int SHAPE_WIDTH = 112;
    private static final int SHAPE_HEIGHT = 72;
    private static final int SHAPE_COLUMNS = 5;
    private static final int RECENT_WIDTH = 200;
    private static final int RECENT_HEIGHT = 125;
    private static final int RECENT_COLUMNS = 3;
    private static final DateTimeFormatter SAVED_DATE = DateTimeFormatter.ofPattern("d MMM yyyy, HH:mm");

    private static final String HOME_PAGE = "home";
    private static final String SETTINGS_PAGE = "settings";
    private static final String ABOUT_PAGE = "about";

    /** The window settings, a scene to open (null for a new scene), and a new scene's picture shape. */
    public record Launch(AppSettings settings, File scene, AspectRatio aspect) {
    }

    private final CompletableFuture<Launch> result;
    private final AppSettings settings;
    private final List<int[]> sizes;
    private final JFrame frame = new JFrame("Kita Studio");
    private final CardLayout pages = new CardLayout();
    private final JPanel pageArea = new JPanel(pages);

    private LaunchWindow(CompletableFuture<Launch> result) {
        this.result = result;
        this.settings = SettingsStore.load();
        this.sizes = SettingsStore.windowSizesThatFit();
        build();
    }

    /** Blocks until the user opens the studio, or returns null if they quit; call from main, not Swing's thread. */
    public static Launch choose() throws InterruptedException {
        // Smooth text in Swing on every system; must be set before the first window appears.
        System.setProperty("awt.useSystemAAFontSettings", "on");
        CompletableFuture<Launch> result = new CompletableFuture<>();
        SwingUtilities.invokeLater(() -> {
            SwingLook.install();
            new LaunchWindow(result).show();
        });
        try {
            return result.get();
        } catch (ExecutionException e) {
            throw new IllegalStateException("The launch window failed", e.getCause());
        }
    }

    private void show() {
        frame.setMinimumSize(MINIMUM_SIZE);
        frame.setSize(MINIMUM_SIZE);
        frame.setLocationRelativeTo(null);
        frame.setVisible(true);
    }

    private void build() {
        pageArea.setOpaque(false);
        pageArea.add(scrolling(buildHomePage()), HOME_PAGE);
        pageArea.add(scrolling(buildSettingsPage()), SETTINGS_PAGE);
        pageArea.add(scrolling(buildAboutPage()), ABOUT_PAGE);

        JPanel root = new JPanel(new BorderLayout());
        root.setBackground(LaunchStyle.CANVAS);
        root.add(buildSidebar(), BorderLayout.WEST);
        root.add(pageArea, BorderLayout.CENTER);

        frame.setContentPane(root);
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

    // The white bar on the left: logo, the two main actions, page links, and Quit at the bottom.
    private JComponent buildSidebar() {
        JPanel sidebar = new JPanel();
        sidebar.setLayout(new BoxLayout(sidebar, BoxLayout.Y_AXIS));
        sidebar.setBackground(LaunchStyle.CARD);
        sidebar.setBorder(BorderFactory.createEmptyBorder(24, 18, 18, 18));
        sidebar.setPreferredSize(new Dimension(SIDEBAR_WIDTH, 0));

        JLabel title = label("Kita Studio", LaunchStyle.medium(17f), LaunchStyle.INK);
        title.setIcon(new ImageIcon(Logo.at(32)));
        title.setIconTextGap(10);
        sidebar.add(title);
        sidebar.add(Box.createVerticalStrut(24));

        PillButton newScene = fullWidth(new PillButton("New scene", PillButton.Look.PRIMARY));
        newScene.addActionListener(event -> openStudio(null, AspectRatio.FREE));
        sidebar.add(newScene);
        sidebar.add(Box.createVerticalStrut(8));
        PillButton open = fullWidth(new PillButton("Open\u2026", PillButton.Look.SOFT));
        open.addActionListener(event -> browseForScene());
        sidebar.add(open);
        sidebar.add(Box.createVerticalStrut(24));

        PillButton home = fullWidth(new PillButton("Home", PillButton.Look.CHOSEN));
        PillButton settingsLink = fullWidth(new PillButton("Settings", PillButton.Look.QUIET));
        PillButton about = fullWidth(new PillButton("About", PillButton.Look.QUIET));
        PillButton[] links = {home, settingsLink, about};
        home.addActionListener(event -> showPage(HOME_PAGE, home, links));
        settingsLink.addActionListener(event -> showPage(SETTINGS_PAGE, settingsLink, links));
        about.addActionListener(event -> showPage(ABOUT_PAGE, about, links));
        sidebar.add(home);
        sidebar.add(Box.createVerticalStrut(4));
        sidebar.add(settingsLink);
        sidebar.add(Box.createVerticalStrut(4));
        sidebar.add(about);

        sidebar.add(Box.createVerticalGlue());
        PillButton quit = fullWidth(new PillButton("Quit", PillButton.Look.QUIET));
        quit.addActionListener(event -> {
            frame.dispose();
            result.complete(null);
        });
        sidebar.add(quit);

        // Pressing Enter starts a new scene.
        frame.getRootPane().setDefaultButton(newScene);
        return sidebar;
    }

    private void showPage(String page, PillButton picked, PillButton[] links) {
        pages.show(pageArea, page);
        for (PillButton link : links) {
            link.setLook(link == picked ? PillButton.Look.CHOSEN : PillButton.Look.QUIET);
        }
    }

    private JComponent buildHomePage() {
        JPanel page = verticalPanel(null);
        page.add(label("Welcome to Kita Studio", LaunchStyle.medium(24f), LaunchStyle.INK));
        page.add(Box.createVerticalStrut(4));
        page.add(label("Start a new scene, or pick up where you left off.", LaunchStyle.regular(14f),
                LaunchStyle.MUTED));
        page.add(Box.createVerticalStrut(28));

        page.add(label("Start a new scene", LaunchStyle.medium(15f), LaunchStyle.INK));
        page.add(Box.createVerticalStrut(10));
        JPanel shapes = new JPanel(new GridLayout(0, SHAPE_COLUMNS, 12, 12));
        shapes.setOpaque(false);
        for (AspectRatio aspect : AspectRatio.PRESETS) {
            shapes.add(shapeTile(aspect));
        }
        shapes.add(customTile());
        // The grid keeps its tiles' size instead of stretching across a wide window.
        JPanel holder = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 0));
        holder.setOpaque(false);
        holder.setAlignmentX(Component.LEFT_ALIGNMENT);
        holder.add(shapes);
        page.add(fixedHeight(holder));
        page.add(Box.createVerticalStrut(28));

        page.add(label("Recent", LaunchStyle.medium(15f), LaunchStyle.INK));
        page.add(Box.createVerticalStrut(10));
        page.add(buildRecent());
        return page;
    }

    // A tile that opens the studio with a new scene cropped to {@code aspect}.
    private LaunchTile shapeTile(AspectRatio aspect) {
        String subtitle = aspect.isFree() ? aspect.getUse() : aspect.getDisplayName() + " \u00B7 " + aspect.getUse();
        LaunchTile tile = new LaunchTile(shapePicture(aspect, false), SHAPE_WIDTH, SHAPE_HEIGHT,
                aspect.getLabel(), subtitle);
        tile.addActionListener(event -> openStudio(null, aspect));
        return tile;
    }

    // A tile that asks for a width and height, then opens the studio with a new scene of that shape.
    private LaunchTile customTile() {
        LaunchTile tile = new LaunchTile(shapePicture(AspectRatio.SQUARE, true), SHAPE_WIDTH, SHAPE_HEIGHT,
                "Custom", "Your own shape");
        tile.addActionListener(event -> askCustomShape());
        return tile;
    }

    // Loops so a too-thin shape is explained and the user can fix the numbers instead of starting over.
    private void askCustomShape() {
        JSpinner width = new JSpinner(new SpinnerNumberModel(3.0, AspectRatio.MIN_SIDE, AspectRatio.MAX_SIDE, 1.0));
        JSpinner height = new JSpinner(new SpinnerNumberModel(2.0, AspectRatio.MIN_SIDE, AspectRatio.MAX_SIDE, 1.0));
        JPanel sides = new JPanel(new GridLayout(0, 2, 8, 8));
        sides.add(new JLabel("Width"));
        sides.add(width);
        sides.add(new JLabel("Height"));
        sides.add(height);
        JPanel panel = new JPanel(new BorderLayout(0, 10));
        panel.add(label("Any units, such as 7 and 5, or 2.39 and 1.", LaunchStyle.regular(12f), LaunchStyle.MUTED),
                BorderLayout.NORTH);
        panel.add(sides, BorderLayout.CENTER);

        while (true) {
            int answer = JOptionPane.showConfirmDialog(frame, panel, "Custom shape",
                    JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE);
            if (answer != JOptionPane.OK_OPTION) {
                return;
            }
            float w = ((Number) width.getValue()).floatValue();
            float h = ((Number) height.getValue()).floatValue();
            String problem = AspectRatio.checkCustom(w, h);
            if (problem == null) {
                openStudio(null, AspectRatio.custom(w, h));
                return;
            }
            JOptionPane.showMessageDialog(frame, problem, "Custom shape", JOptionPane.WARNING_MESSAGE);
        }
    }

    // A drawing of the picture shape: an outlined frame; dashed for Free, because it has no fixed shape.
    // With {@code plus}, a plus sign in the middle stands for "make your own".
    private static BufferedImage shapePicture(AspectRatio aspect, boolean plus) {
        BufferedImage picture = new BufferedImage(SHAPE_WIDTH, SHAPE_HEIGHT, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = picture.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        float[] frame = aspect.fit(SHAPE_WIDTH * 0.62f, SHAPE_HEIGHT * 0.62f);
        int x = Math.round(SHAPE_WIDTH * 0.19f + frame[0]);
        int y = Math.round(SHAPE_HEIGHT * 0.19f + frame[1]);
        int width = Math.round(frame[2]);
        int height = Math.round(frame[3]);
        g.setColor(LaunchStyle.CARD);
        g.fillRoundRect(x, y, width, height, 6, 6);
        g.setColor(LaunchStyle.INK);
        g.setStroke(aspect.isFree()
                ? new BasicStroke(1.5f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND, 1f, new float[] {4f, 4f}, 0f)
                : new BasicStroke(1.5f));
        g.drawRoundRect(x, y, width, height, 6, 6);
        if (plus) {
            g.setStroke(new BasicStroke(1.5f));
            int centreX = x + width / 2;
            int centreY = y + height / 2;
            g.drawLine(centreX - 7, centreY, centreX + 7, centreY);
            g.drawLine(centreX, centreY - 7, centreX, centreY + 7);
        }
        g.dispose();
        return picture;
    }

    // The recent scenes as a grid of preview tiles, or a note when there are none yet.
    private JComponent buildRecent() {
        List<File> scenes = SettingsStore.recentScenes();
        if (scenes.isEmpty()) {
            JPanel empty = verticalPanel(LaunchStyle.CARD);
            empty.add(label("No saved scenes yet", LaunchStyle.medium(13f), LaunchStyle.INK));
            empty.add(Box.createVerticalStrut(2));
            empty.add(label("Scenes you save in the studio show up here.", LaunchStyle.regular(12f),
                    LaunchStyle.MUTED));
            return fixedHeight(empty);
        }
        JPanel grid = new JPanel(new GridLayout(0, RECENT_COLUMNS, 12, 12));
        grid.setOpaque(false);
        for (File scene : scenes) {
            String name = scene.getName().replace(SceneFile.EXTENSION, "");
            String saved = SAVED_DATE.format(Instant.ofEpochMilli(scene.lastModified()).atZone(ZoneId.systemDefault()));
            LaunchTile tile = new LaunchTile(SceneFile.readThumbnail(scene), RECENT_WIDTH, RECENT_HEIGHT, name, saved);
            tile.setToolTipText(scene.getPath());
            tile.addActionListener(event -> openStudio(scene, null));
            grid.add(tile);
        }
        // The grid keeps its tiles' size instead of stretching across a wide window.
        JPanel holder = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 0));
        holder.setOpaque(false);
        holder.setAlignmentX(Component.LEFT_ALIGNMENT);
        holder.add(grid);
        return fixedHeight(holder);
    }

    // Lets the user pick any saved scene file to open the studio with.
    private void browseForScene() {
        JFileChooser chooser = new JFileChooser();
        chooser.setDialogTitle("Open a scene");
        chooser.setFileFilter(new FileNameExtensionFilter("Kita Studio scenes (.kitas)", "kitas"));
        if (chooser.showOpenDialog(frame) == JFileChooser.APPROVE_OPTION) {
            openStudio(chooser.getSelectedFile(), null);
        }
    }

    private JComponent buildSettingsPage() {
        JPanel page = verticalPanel(null);
        page.add(label("Settings", LaunchStyle.medium(24f), LaunchStyle.INK));
        page.add(Box.createVerticalStrut(4));
        page.add(label("Remembered for next time. You can also change them in the studio.",
                LaunchStyle.regular(14f), LaunchStyle.MUTED));
        page.add(Box.createVerticalStrut(28));

        JPanel card = verticalPanel(LaunchStyle.CARD);
        card.add(label("Window size", LaunchStyle.medium(13f), LaunchStyle.INK));
        String[] sizeNames = new String[sizes.size()];
        for (int i = 0; i < sizes.size(); i++) {
            sizeNames[i] = sizes.get(i)[0] + " \u00D7 " + sizes.get(i)[1];
        }
        card.add(options(sizeNames, savedSizeIndex(), 3,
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
        card.add(Box.createVerticalStrut(14));

        // The same choices as the studio's Autosave button and Settings page.
        card.add(label("Autosave", LaunchStyle.medium(13f), LaunchStyle.INK));
        card.add(options(new String[] {"Off", "On"}, settings.getBoolean(Workspace.AUTOSAVE_SETTING) ? 1 : 0, 2,
                index -> settings.putBoolean(Workspace.AUTOSAVE_SETTING, index == 1)));
        int[] minutes = Workspace.AUTOSAVE_MINUTES;
        String[] intervals = new String[minutes.length];
        int pickedInterval = 0;
        int savedMinutes = Workspace.knownInterval(settings.getInteger(Workspace.AUTOSAVE_MINUTES_SETTING));
        for (int i = 0; i < minutes.length; i++) {
            intervals[i] = "Every " + minutes[i] + " min";
            if (minutes[i] == savedMinutes) {
                pickedInterval = i;
            }
        }
        card.add(options(intervals, pickedInterval, minutes.length,
                index -> settings.putInteger(Workspace.AUTOSAVE_MINUTES_SETTING, minutes[index])));
        card.add(label("Saves the open scene to its own file when it has changed.",
                LaunchStyle.regular(12f), LaunchStyle.MUTED));
        card.add(label("A new scene is autosaved once it has been saved.", LaunchStyle.regular(12f),
                LaunchStyle.MUTED));
        // A readable width for the card, however wide the window is.
        card.setMaximumSize(new Dimension(560, card.getPreferredSize().height));
        page.add(card);
        return page;
    }

    private JComponent buildAboutPage() {
        JPanel page = verticalPanel(null);
        JLabel name = label(AppInfo.NAME, LaunchStyle.medium(24f), LaunchStyle.INK);
        name.setIcon(new ImageIcon(Logo.at(48)));
        name.setIconTextGap(14);
        page.add(name);
        page.add(Box.createVerticalStrut(4));
        page.add(label("Version " + AppInfo.VERSION, LaunchStyle.regular(14f), LaunchStyle.MUTED));
        page.add(Box.createVerticalStrut(28));

        JPanel card = verticalPanel(LaunchStyle.CARD);
        card.add(label(AppInfo.DESCRIPTION, LaunchStyle.regular(13f), LaunchStyle.INK));
        card.add(Box.createVerticalStrut(6));
        card.add(label(JmeVersion.FULL_NAME + " \u00B7 Java " + System.getProperty("java.version"),
                LaunchStyle.regular(12f), LaunchStyle.MUTED));
        card.add(Box.createVerticalStrut(14));
        JLabel status = label(" ", LaunchStyle.regular(12f), LaunchStyle.MUTED);
        PillButton project = new PillButton("Project page", PillButton.Look.SOFT);
        project.setAlignmentX(Component.LEFT_ALIGNMENT);
        project.addActionListener(event -> openProjectPage(status));
        card.add(project);
        card.add(Box.createVerticalStrut(4));
        card.add(status);
        card.setMaximumSize(new Dimension(560, card.getPreferredSize().height));
        page.add(card);
        page.add(Box.createVerticalStrut(28));

        page.add(label("Credits", LaunchStyle.medium(15f), LaunchStyle.INK));
        page.add(Box.createVerticalStrut(4));
        page.add(label(AppInfo.NAME + " is built on free and open work by others. Thank you.",
                LaunchStyle.regular(13f), LaunchStyle.MUTED));
        page.add(Box.createVerticalStrut(10));
        JPanel credits = verticalPanel(LaunchStyle.CARD);
        for (AppInfo.Credit credit : AppInfo.CREDITS) {
            credits.add(label(credit.name(), LaunchStyle.medium(13f), LaunchStyle.INK));
            credits.add(label(credit.use(), LaunchStyle.regular(12f), LaunchStyle.MUTED));
            credits.add(Box.createVerticalStrut(8));
        }
        credits.setMaximumSize(new Dimension(560, credits.getPreferredSize().height));
        page.add(credits);
        return page;
    }

    // Starting a browser can block, so it runs on its own thread; the message comes back on Swing's thread.
    private static void openProjectPage(JLabel status) {
        status.setText("Opening your browser\u2026");
        Thread opener = new Thread(() -> {
            String message;
            try {
                Desktop.getDesktop().browse(URI.create(AppInfo.REPOSITORY_URL));
                message = "Opened in your browser.";
            } catch (Exception e) {
                // Some Linux setups have no browser Java can start.
                message = "Could not open a browser. Visit " + AppInfo.REPOSITORY_URL;
            }
            String shown = message;
            SwingUtilities.invokeLater(() -> status.setText(shown));
        }, "OpenBrowser");
        opener.setDaemon(true);
        opener.start();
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

    // A page that scrolls up and down when the window is too short for it.
    private static JComponent scrolling(JComponent page) {
        page.setBorder(BorderFactory.createEmptyBorder(32, 32, 32, 32));
        JScrollPane scroll = new JScrollPane(page, JScrollPane.VERTICAL_SCROLLBAR_AS_NEEDED,
                JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
        scroll.setBorder(null);
        scroll.getViewport().setBackground(LaunchStyle.CANVAS);
        scroll.getVerticalScrollBar().setUnitIncrement(16);
        scroll.getVerticalScrollBar().setUI(new SlimScrollBarUI());
        scroll.getVerticalScrollBar().setOpaque(false);
        return scroll;
    }

    // A column of components; with a colour it becomes a rounded card.
    private static JPanel verticalPanel(Color cardColour) {
        JPanel panel = cardColour == null ? new JPanel() : new RoundedPanel(null, cardColour);
        panel.setLayout(new BoxLayout(panel, BoxLayout.Y_AXIS));
        panel.setOpaque(false);
        panel.setAlignmentX(Component.LEFT_ALIGNMENT);
        return panel;
    }

    // Stops a box column from stretching {@code component} taller than it needs to be.
    private static <T extends JComponent> T fixedHeight(T component) {
        component.setMaximumSize(new Dimension(Integer.MAX_VALUE, component.getPreferredSize().height));
        return component;
    }

    // Makes a sidebar button as wide as the sidebar.
    private static PillButton fullWidth(PillButton button) {
        button.setAlignmentX(Component.LEFT_ALIGNMENT);
        button.setMaximumSize(new Dimension(Integer.MAX_VALUE, button.getPreferredSize().height));
        return button;
    }

    private static JLabel label(String text, Font font, Color colour) {
        JLabel label = new JLabel(text);
        label.setFont(font);
        label.setForeground(colour);
        label.setAlignmentX(Component.LEFT_ALIGNMENT);
        return label;
    }

    // Opens the studio with {@code scene} loaded, or with a new scene cropped to {@code aspect}.
    private void openStudio(File scene, AspectRatio aspect) {
        SettingsStore.save(settings);
        frame.dispose();
        result.complete(new Launch(settings, scene, aspect));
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
