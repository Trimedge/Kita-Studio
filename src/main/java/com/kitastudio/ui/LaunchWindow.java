package com.kitastudio.ui;

import com.jme3.system.AppSettings;
import com.jme3.system.JmeVersion;
import com.kitastudio.AppInfo;
import com.kitastudio.camera.AspectRatio;
import com.kitastudio.camera.Quality;
import com.kitastudio.io.AppLog;
import com.kitastudio.io.SceneFile;
import com.kitastudio.io.ThemeLibrary;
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
import java.io.IOException;
import java.net.URI;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;
import java.util.function.Consumer;
import java.util.function.IntConsumer;
import java.util.regex.Pattern;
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
import javax.swing.JTextField;
import javax.swing.SpinnerNumberModel;
import javax.swing.SwingUtilities;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.filechooser.FileNameExtensionFilter;

/** The Swing launch window shown before the engine starts, so engine-thread rules do not apply here. */
public final class LaunchWindow {

    // Wide enough for a row of five shape tiles next to the sidebar.
    private static final Dimension MINIMUM_SIZE = new Dimension(980, 640);
    private static final int SIDEBAR_WIDTH = 200;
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

    public record Launch(AppSettings settings, File scene, AspectRatio aspect) {
    }

    private final CompletableFuture<Launch> result;
    private final AppSettings settings;
    private final List<int[]> sizes;
    private final JFrame frame = new JFrame("Kita Studio");
    private final CardLayout pages = new CardLayout();
    private final JPanel pageArea = new JPanel(pages);
    private final Runnable themeChange = () -> SwingUtilities.invokeLater(this::retheme);
    private String currentPage = HOME_PAGE;

    private LaunchWindow(CompletableFuture<Launch> result) {
        this.result = result;
        this.settings = SettingsStore.load();
        this.sizes = SettingsStore.windowSizesThatFit();
        AppTheme.onChange(themeChange);
        build();
    }

    /** Call from main, not Swing's thread; returns null if the user quits. */
    public static Launch choose() throws InterruptedException {
        // Smooth text in Swing on every system; must be set before the first window appears.
        System.setProperty("awt.useSystemAAFontSettings", "on");
        CompletableFuture<Launch> result = new CompletableFuture<>();
        SwingUtilities.invokeLater(() -> {
            SwingLook.apply();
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

    // The sidebar and the root keep the colours they were built with, so a theme change builds all of it again.
    private JComponent buildContent() {
        pageArea.removeAll();
        pageArea.setOpaque(false);
        pageArea.add(scrolling(buildHomePage()), HOME_PAGE);
        pageArea.add(scrolling(buildSettingsPage()), SETTINGS_PAGE);
        pageArea.add(scrolling(buildAboutPage()), ABOUT_PAGE);
        pages.show(pageArea, currentPage);

        JPanel root = new JPanel(new BorderLayout());
        root.setBackground(LaunchStyle.canvas());
        root.add(buildSidebar(), BorderLayout.WEST);
        root.add(pageArea, BorderLayout.CENTER);
        return root;
    }

    private void build() {
        frame.setContentPane(buildContent());
        frame.setResizable(true);
        frame.setIconImages(java.util.Arrays.asList(Logo.windowIcons()));
        frame.setDefaultCloseOperation(JFrame.DISPOSE_ON_CLOSE);
        frame.addWindowListener(new WindowAdapter() {
            @Override
            public void windowClosing(WindowEvent event) {
                result.complete(null);
            }

            @Override
            public void windowClosed(WindowEvent event) {
                AppTheme.removeOnChange(themeChange);
            }
        });
    }

    private JComponent buildSidebar() {
        JPanel sidebar = new JPanel();
        sidebar.setLayout(new BoxLayout(sidebar, BoxLayout.Y_AXIS));
        sidebar.setBackground(LaunchStyle.card());
        sidebar.setBorder(BorderFactory.createEmptyBorder(24, 18, 18, 18));
        sidebar.setPreferredSize(new Dimension(SIDEBAR_WIDTH, 0));

        JLabel title = label("Kita Studio", LaunchStyle.medium(17f), LaunchStyle.ink());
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
        sidebar.add(Box.createVerticalStrut(8));
        PillButton makePack = fullWidth(new PillButton("Make a pack\u2026", PillButton.Look.SOFT));
        // Packs added here are read when the studio opens.
        makePack.addActionListener(event -> PackMaker.open(null, () -> { }));
        sidebar.add(makePack);
        sidebar.add(Box.createVerticalStrut(24));

        PillButton home = fullWidth(new PillButton("Home", lookFor(HOME_PAGE)));
        PillButton settingsLink = fullWidth(new PillButton("Settings", lookFor(SETTINGS_PAGE)));
        PillButton about = fullWidth(new PillButton("About", lookFor(ABOUT_PAGE)));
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

        frame.getRootPane().setDefaultButton(newScene);
        return sidebar;
    }

    private void showPage(String page, PillButton picked, PillButton[] links) {
        currentPage = page;
        pages.show(pageArea, page);
        for (PillButton link : links) {
            link.setLook(link == picked ? PillButton.Look.CHOSEN : PillButton.Look.QUIET);
        }
    }

    private PillButton.Look lookFor(String page) {
        return page.equals(currentPage) ? PillButton.Look.CHOSEN : PillButton.Look.QUIET;
    }

    private JComponent buildHomePage() {
        JPanel page = verticalPanel(null);
        page.add(label("Welcome to Kita Studio", LaunchStyle.medium(24f), LaunchStyle.ink()));
        page.add(Box.createVerticalStrut(4));
        page.add(label("Start a new scene, or pick up where you left off.", LaunchStyle.regular(14f),
                LaunchStyle.muted()));
        page.add(Box.createVerticalStrut(28));

        page.add(label("Start a new scene", LaunchStyle.medium(15f), LaunchStyle.ink()));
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

        page.add(label("Recent", LaunchStyle.medium(15f), LaunchStyle.ink()));
        page.add(Box.createVerticalStrut(10));
        page.add(buildRecent());
        return page;
    }

    private LaunchTile shapeTile(AspectRatio aspect) {
        String subtitle = aspect.isFree() ? aspect.getUse() : aspect.getDisplayName() + " \u00B7 " + aspect.getUse();
        LaunchTile tile = new LaunchTile(shapePicture(aspect, false), SHAPE_WIDTH, SHAPE_HEIGHT,
                aspect.getLabel(), subtitle);
        tile.addActionListener(event -> openStudio(null, aspect));
        return tile;
    }

    private LaunchTile customTile() {
        LaunchTile tile = new LaunchTile(shapePicture(AspectRatio.SQUARE, true), SHAPE_WIDTH, SHAPE_HEIGHT,
                "Custom", "Your own shape");
        tile.addActionListener(event -> askCustomShape());
        return tile;
    }

    // Loops so a too-thin shape can be fixed instead of starting over.
    private void askCustomShape() {
        JSpinner width = new JSpinner(new SpinnerNumberModel(3.0, AspectRatio.MIN_SIDE, AspectRatio.MAX_SIDE, 1.0));
        JSpinner height = new JSpinner(new SpinnerNumberModel(2.0, AspectRatio.MIN_SIDE, AspectRatio.MAX_SIDE, 1.0));
        JPanel sides = new JPanel(new GridLayout(0, 2, 8, 8));
        sides.add(new JLabel("Width"));
        sides.add(width);
        sides.add(new JLabel("Height"));
        sides.add(height);
        JPanel panel = new JPanel(new BorderLayout(0, 10));
        panel.add(label("Use any units, like 7 and 5, or 2.39 and 1.", LaunchStyle.regular(12f), LaunchStyle.muted()),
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

    // Dashed for Free, because it has no fixed shape.
    private static BufferedImage shapePicture(AspectRatio aspect, boolean plus) {
        BufferedImage picture = new BufferedImage(SHAPE_WIDTH, SHAPE_HEIGHT, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = picture.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        float[] frame = aspect.fit(SHAPE_WIDTH * 0.62f, SHAPE_HEIGHT * 0.62f);
        int x = Math.round(SHAPE_WIDTH * 0.19f + frame[0]);
        int y = Math.round(SHAPE_HEIGHT * 0.19f + frame[1]);
        int width = Math.round(frame[2]);
        int height = Math.round(frame[3]);
        g.setColor(LaunchStyle.card());
        g.fillRoundRect(x, y, width, height, 6, 6);
        g.setColor(LaunchStyle.ink());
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

    private JComponent buildRecent() {
        List<File> scenes = SettingsStore.recentScenes();
        if (scenes.isEmpty()) {
            JPanel empty = verticalPanel(LaunchStyle.card());
            empty.add(label("No saved scenes yet", LaunchStyle.medium(13f), LaunchStyle.ink()));
            empty.add(Box.createVerticalStrut(2));
            empty.add(label("Scenes you save in the studio will appear here.", LaunchStyle.regular(12f),
                    LaunchStyle.muted()));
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
        page.add(label("Settings", LaunchStyle.medium(24f), LaunchStyle.ink()));
        page.add(Box.createVerticalStrut(4));
        page.add(label("These are remembered for next time. You can change most of them in the studio too.",
                LaunchStyle.regular(14f), LaunchStyle.muted()));
        page.add(Box.createVerticalStrut(28));
        page.add(buildAccountCard());
        page.add(Box.createVerticalStrut(16));
        page.add(buildThemeCard());
        page.add(Box.createVerticalStrut(16));

        JPanel card = verticalPanel(LaunchStyle.card());
        card.add(label("Window size", LaunchStyle.medium(13f), LaunchStyle.ink()));
        String[] sizeNames = new String[sizes.size()];
        for (int i = 0; i < sizes.size(); i++) {
            sizeNames[i] = sizes.get(i)[0] + " \u00D7 " + sizes.get(i)[1];
        }
        card.add(options(sizeNames, savedSizeIndex(), 3,
                index -> settings.setResolution(sizes.get(index)[0], sizes.get(index)[1])));
        card.add(Box.createVerticalStrut(14));

        card.add(label("Display", LaunchStyle.medium(13f), LaunchStyle.ink()));
        card.add(options(new String[] {"Window", "Full screen"}, settings.isFullscreen() ? 1 : 0, 2,
                index -> settings.setFullscreen(index == 1)));
        card.add(Box.createVerticalStrut(14));

        card.add(label("Vertical sync", LaunchStyle.medium(13f), LaunchStyle.ink()));
        card.add(options(new String[] {"On", "Off"}, settings.isVSync() ? 0 : 1, 2,
                index -> settings.setVSync(index == 0)));
        card.add(label("On prevents tearing. Off can feel smoother on fast screens.",
                LaunchStyle.regular(12f), LaunchStyle.muted()));
        card.add(Box.createVerticalStrut(14));

        card.add(label("Quality", LaunchStyle.medium(13f), LaunchStyle.ink()));
        Quality[] qualities = Quality.values();
        String[] qualityNames = new String[qualities.length];
        for (int i = 0; i < qualities.length; i++) {
            qualityNames[i] = qualities[i].getDisplayName();
        }
        card.add(options(qualityNames, Quality.readFrom(settings).ordinal(), qualities.length,
                index -> qualities[index].writeTo(settings)));
        card.add(label("Controls shadow detail and smooth edges. Low is best for laptops. Exports always use High.",
                LaunchStyle.regular(12f), LaunchStyle.muted()));
        card.add(Box.createVerticalStrut(14));

        card.add(label("Shadows", LaunchStyle.medium(13f), LaunchStyle.ink()));
        card.add(options(new String[] {"On", "Off"}, settings.getBoolean(Workspace.SHADOWS_OFF_SETTING) ? 1 : 0, 2,
                index -> settings.putBoolean(Workspace.SHADOWS_OFF_SETTING, index == 1)));
        card.add(label("Off is fastest on laptops. Exports always have shadows.",
                LaunchStyle.regular(12f), LaunchStyle.muted()));
        card.add(Box.createVerticalStrut(14));

        // The same choices as the studio's Autosave button and Settings page.
        card.add(label("Autosave", LaunchStyle.medium(13f), LaunchStyle.ink()));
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
        card.add(label("Saves the open scene to its file whenever it has changed.",
                LaunchStyle.regular(12f), LaunchStyle.muted()));
        card.add(label("New scenes are autosaved after you save them once.", LaunchStyle.regular(12f),
                LaunchStyle.muted()));
        card.add(Box.createVerticalStrut(14));

        card.add(label("Tray mode", LaunchStyle.medium(13f), LaunchStyle.ink()));
        if (TrayMode.isSupported()) {
            card.add(options(new String[] {"Off", "On"}, settings.getBoolean(Workspace.TRAY_SETTING) ? 1 : 0, 2,
                    index -> settings.putBoolean(Workspace.TRAY_SETTING, index == 1)));
            card.add(label("Closing the studio window hides it in the tray, where an icon can take a photo.",
                    LaunchStyle.regular(12f), LaunchStyle.muted()));
        } else {
            card.add(label("Not available on this computer.", LaunchStyle.regular(12f), LaunchStyle.muted()));
        }
        card.setMaximumSize(new Dimension(560, card.getPreferredSize().height));
        page.add(card);
        page.add(Box.createVerticalStrut(16));
        page.add(buildDeveloperCard());
        return page;
    }

    private JComponent buildDeveloperCard() {
        JPanel card = verticalPanel(LaunchStyle.card());
        card.add(label("Debug mode", LaunchStyle.medium(13f), LaunchStyle.ink()));
        // Turned on for this run by --debug, whatever the setting says.
        boolean fromFlag = AppLog.isDebug() && !Workspace.isDebugOn(settings);
        card.add(options(new String[] {"Off", "On"}, Workspace.isDebugOn(settings) ? 1 : 0, 2, index -> {
            settings.putBoolean(Workspace.DEBUG_SETTING, index == 1);
            AppLog.setDebug(index == 1 || fromFlag);
        }));
        card.add(label("For developers. Writes more detail to the log, adds Logs to the studio's menu and shows",
                LaunchStyle.regular(12f), LaunchStyle.muted()));
        card.add(label("the technical details in error messages.", LaunchStyle.regular(12f), LaunchStyle.muted()));
        card.add(Box.createVerticalStrut(10));
        JLabel status = label("Logs are kept in " + AppLog.folder(), LaunchStyle.regular(12f), LaunchStyle.muted());
        PillButton folder = new PillButton("Open log folder", PillButton.Look.SOFT);
        folder.setAlignmentX(Component.LEFT_ALIGNMENT);
        folder.addActionListener(event -> ErrorWindow.openLogFolder(
                message -> SwingUtilities.invokeLater(() -> status.setText(message))));
        card.add(folder);
        card.add(Box.createVerticalStrut(4));
        card.add(status);
        card.setMaximumSize(new Dimension(560, card.getPreferredSize().height));
        return card;
    }

    private void retheme() {
        SwingLook.apply();
        frame.setContentPane(buildContent());
        frame.revalidate();
        frame.repaint();
    }

    private JComponent buildThemeCard() {
        JPanel card = verticalPanel(LaunchStyle.card());
        card.add(label("Theme", LaunchStyle.medium(13f), LaunchStyle.ink()));
        card.add(label("Light, Dark and Black come with the program. Themes you make are saved on this computer.",
                LaunchStyle.regular(12f), LaunchStyle.muted()));
        String active = AppTheme.currentId();
        int picked = switch (active) {
            case "light" -> 0;
            case "dark" -> 1;
            case "black" -> 2;
            default -> -1;
        };
        card.add(options(new String[] {"Light", "Dark", "Black"}, picked, 3, index -> {
            if (index < 0) {
                return;
            }
            String next = new String[] {"light", "dark", "black"}[index];
            if (!next.equals(AppTheme.currentId())) {
                AppTheme.useBuiltin(next);
            }
        }));
        for (ThemePalette theme : ThemeLibrary.forUser().list()) {
            PillButton button = new PillButton(theme.name, theme.id.equals(AppTheme.currentId())
                    ? PillButton.Look.CHOSEN : PillButton.Look.SOFT);
            button.setAlignmentX(Component.LEFT_ALIGNMENT);
            button.addActionListener(event -> {
                if (!theme.id.equals(AppTheme.currentId())) {
                    AppTheme.useCustom(theme);
                }
            });
            card.add(Box.createVerticalStrut(6));
            card.add(button);
        }
        card.add(Box.createVerticalStrut(10));
        PillButton make = new PillButton("New theme\u2026", PillButton.Look.SOFT);
        make.setAlignmentX(Component.LEFT_ALIGNMENT);
        make.addActionListener(event -> askTheme(false));
        card.add(make);
        if (ThemePalette.builtin(AppTheme.currentId()) == null) {
            card.add(Box.createVerticalStrut(6));
            PillButton edit = new PillButton("Edit theme\u2026", PillButton.Look.SOFT);
            edit.setAlignmentX(Component.LEFT_ALIGNMENT);
            edit.addActionListener(event -> askTheme(true));
            card.add(edit);
        }
        card.setMaximumSize(new Dimension(560, card.getPreferredSize().height));
        return card;
    }

    private void askTheme(boolean edit) {
        ThemePalette current = AppTheme.current();
        String previousName = edit ? current.name : null;
        String previousId = edit ? current.id : null;
        JTextField name = new JTextField(edit ? current.name : "My theme");
        JTextField canvas = new JTextField(ThemePalette.hex(current.canvas));
        JTextField cards = new JTextField(ThemePalette.hex(current.surface));
        JTextField text = new JTextField(ThemePalette.hex(current.ink));
        JTextField muted = new JTextField(ThemePalette.hex(current.muted));
        JTextField buttons = new JTextField(ThemePalette.hex(current.soft));
        JTextField accent = new JTextField(ThemePalette.hex(current.accent));
        JPanel form = new JPanel(new GridLayout(0, 1, 0, 4));
        form.add(new JLabel("Name"));
        form.add(name);
        addColour(form, "Canvas", canvas);
        addColour(form, "Cards", cards);
        addColour(form, "Text", text);
        addColour(form, "Muted", muted);
        addColour(form, "Buttons", buttons);
        addColour(form, "Accent", accent);
        form.add(new JLabel("Colours look like #B154F9."));
        String title = edit ? "Edit theme" : "New theme";
        while (true) {
            int choice = JOptionPane.showConfirmDialog(frame, form, title, JOptionPane.OK_CANCEL_OPTION,
                    JOptionPane.PLAIN_MESSAGE);
            if (choice != JOptionPane.OK_OPTION) {
                return;
            }
            String cleaned = name.getText().strip();
            if (cleaned.isEmpty()) {
                JOptionPane.showMessageDialog(frame, "A theme needs a name");
                continue;
            }
            if (cleaned.equalsIgnoreCase("Light") || cleaned.equalsIgnoreCase("Dark")
                    || cleaned.equalsIgnoreCase("Black")) {
                JOptionPane.showMessageDialog(frame, "Light, Dark and Black are built in");
                continue;
            }
            int canvasColour;
            int cardColour;
            int inkColour;
            int mutedColour;
            int softColour;
            int accentColour;
            try {
                canvasColour = parseColour(canvas.getText());
                cardColour = parseColour(cards.getText());
                inkColour = parseColour(text.getText());
                mutedColour = parseColour(muted.getText());
                softColour = parseColour(buttons.getText());
                accentColour = parseColour(accent.getText());
            } catch (IllegalArgumentException e) {
                JOptionPane.showMessageDialog(frame, "Colours look like #B154F9");
                continue;
            }
            ThemePalette theme = ThemePalette.custom(cleaned, canvasColour, cardColour, inkColour, mutedColour,
                    softColour, accentColour);
            try {
                ThemeLibrary library = ThemeLibrary.forUser();
                library.save(theme);
                if (previousId != null && !previousId.equals(theme.id)) {
                    library.delete(previousName);
                }
                AppTheme.useCustom(theme);
            } catch (IOException e) {
                JOptionPane.showMessageDialog(frame, "Could not save the theme");
            }
            return;
        }
    }

    private static void addColour(JPanel form, String label, JTextField field) {
        form.add(new JLabel(label));
        form.add(field);
    }

    private static int parseColour(String text) {
        String trimmed = text.strip();
        if (!trimmed.matches("#[0-9A-Fa-f]{6}")) {
            throw new IllegalArgumentException(trimmed);
        }
        return Integer.parseInt(trimmed.substring(1), 16);
    }

    // Stays on this computer, in the settings file; it signs comments in the studio. No sign-in, no server.
    private JComponent buildAccountCard() {
        JPanel card = verticalPanel(LaunchStyle.card());
        card.add(label("Account", LaunchStyle.medium(13f), LaunchStyle.ink()));
        card.add(label("Your name goes on the comments you write. It stays on this computer.",
                LaunchStyle.regular(12f), LaunchStyle.muted()));
        card.add(Box.createVerticalStrut(10));

        card.add(label("Name", LaunchStyle.regular(12f), LaunchStyle.muted()));
        String savedName = settings.getString(Workspace.ACCOUNT_NAME_SETTING);
        card.add(textField(savedName == null ? System.getProperty("user.name", "") : savedName,
                text -> settings.putString(Workspace.ACCOUNT_NAME_SETTING, text.strip())));
        card.add(Box.createVerticalStrut(10));

        card.add(label("Email", LaunchStyle.regular(12f), LaunchStyle.muted()));
        JLabel emailProblem = label(" ", LaunchStyle.regular(12f), LaunchStyle.muted());
        String savedEmail = settings.getString(Workspace.ACCOUNT_EMAIL_SETTING);
        card.add(textField(savedEmail == null ? "" : savedEmail, text -> {
            settings.putString(Workspace.ACCOUNT_EMAIL_SETTING, text.strip());
            // Kept even if odd: it is only shown to people who read the comments.
            emailProblem.setText(text.isBlank() || EMAIL.matcher(text.strip()).matches() ? " "
                    : "This doesn't look like an email address.");
        }));
        card.add(emailProblem);
        card.add(label("Optional. People who read your comments can use it to reply.", LaunchStyle.regular(12f),
                LaunchStyle.muted()));
        card.setMaximumSize(new Dimension(560, card.getPreferredSize().height));
        return card;
    }

    private static final Pattern EMAIL = Pattern.compile("[^@\\s]+@[^@\\s]+\\.[^@\\s]+");

    // Tells onChange the whole text after every edit, and once at the start.
    static JTextField textField(String start, Consumer<String> onChange) {
        JTextField field = new JTextField(start);
        field.setFont(LaunchStyle.regular(13f));
        field.setAlignmentX(Component.LEFT_ALIGNMENT);
        fixedHeight(field);
        field.getDocument().addDocumentListener(new DocumentListener() {
            @Override
            public void insertUpdate(DocumentEvent event) {
                onChange.accept(field.getText());
            }

            @Override
            public void removeUpdate(DocumentEvent event) {
                onChange.accept(field.getText());
            }

            @Override
            public void changedUpdate(DocumentEvent event) {
                onChange.accept(field.getText());
            }
        });
        onChange.accept(start);
        return field;
    }

    private JComponent buildAboutPage() {
        JPanel page = verticalPanel(null);
        JLabel name = label(AppInfo.NAME, LaunchStyle.medium(24f), LaunchStyle.ink());
        name.setIcon(new ImageIcon(Logo.at(48)));
        name.setIconTextGap(14);
        page.add(name);
        page.add(Box.createVerticalStrut(4));
        page.add(label("Version " + AppInfo.VERSION, LaunchStyle.regular(14f), LaunchStyle.muted()));
        page.add(Box.createVerticalStrut(28));

        JPanel card = verticalPanel(LaunchStyle.card());
        card.add(label(AppInfo.DESCRIPTION, LaunchStyle.regular(13f), LaunchStyle.ink()));
        card.add(Box.createVerticalStrut(6));
        card.add(label(JmeVersion.FULL_NAME + " \u00B7 Java " + System.getProperty("java.version"),
                LaunchStyle.regular(12f), LaunchStyle.muted()));
        card.add(Box.createVerticalStrut(14));
        JLabel status = label(" ", LaunchStyle.regular(12f), LaunchStyle.muted());
        PillButton project = new PillButton("Project page", PillButton.Look.SOFT);
        project.setAlignmentX(Component.LEFT_ALIGNMENT);
        project.addActionListener(event -> openProjectPage(status));
        card.add(project);
        card.add(Box.createVerticalStrut(4));
        card.add(status);
        card.setMaximumSize(new Dimension(560, card.getPreferredSize().height));
        page.add(card);
        page.add(Box.createVerticalStrut(28));

        page.add(label("Credits", LaunchStyle.medium(15f), LaunchStyle.ink()));
        page.add(Box.createVerticalStrut(4));
        page.add(label(AppInfo.NAME + " is built on free and open work by others. Thank you.",
                LaunchStyle.regular(13f), LaunchStyle.muted()));
        page.add(Box.createVerticalStrut(10));
        JPanel credits = verticalPanel(LaunchStyle.card());
        for (AppInfo.Credit credit : AppInfo.CREDITS) {
            credits.add(label(credit.name(), LaunchStyle.medium(13f), LaunchStyle.ink()));
            credits.add(label(credit.use(), LaunchStyle.regular(12f), LaunchStyle.muted()));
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

    static JComponent scrolling(JComponent page) {
        page.setBorder(BorderFactory.createEmptyBorder(32, 32, 32, 32));
        JScrollPane scroll = new JScrollPane(page, JScrollPane.VERTICAL_SCROLLBAR_AS_NEEDED,
                JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
        scroll.setBorder(null);
        scroll.getViewport().setBackground(LaunchStyle.canvas());
        scroll.getVerticalScrollBar().setUnitIncrement(16);
        scroll.getVerticalScrollBar().setUI(new SlimScrollBarUI());
        scroll.getVerticalScrollBar().setOpaque(false);
        return scroll;
    }

    static JPanel verticalPanel(Color cardColour) {
        JPanel panel = cardColour == null ? new JPanel() : new RoundedPanel(null, cardColour);
        panel.setLayout(new BoxLayout(panel, BoxLayout.Y_AXIS));
        panel.setOpaque(false);
        panel.setAlignmentX(Component.LEFT_ALIGNMENT);
        return panel;
    }

    static <T extends JComponent> T fixedHeight(T component) {
        component.setMaximumSize(new Dimension(Integer.MAX_VALUE, component.getPreferredSize().height));
        return component;
    }

    private static PillButton fullWidth(PillButton button) {
        button.setAlignmentX(Component.LEFT_ALIGNMENT);
        button.setMaximumSize(new Dimension(Integer.MAX_VALUE, button.getPreferredSize().height));
        return button;
    }

    static JLabel label(String text, Font font, Color colour) {
        JLabel label = new JLabel(text);
        label.setFont(font);
        label.setForeground(colour);
        label.setAlignmentX(Component.LEFT_ALIGNMENT);
        return label;
    }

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
