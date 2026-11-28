package com.kitastudio.ui;

import com.kitastudio.AppInfo;
import com.kitastudio.io.AppLog;
import java.awt.BorderLayout;
import java.awt.Desktop;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Toolkit;
import java.awt.datatransfer.StringSelection;
import java.lang.reflect.InvocationTargetException;
import java.nio.file.Files;
import java.util.function.Consumer;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;
import javax.swing.SwingUtilities;

/** A Swing error window, for when the studio itself cannot show one: before it opens, or when the engine fails. */
public final class ErrorWindow {

    private static final int WIDTH = 520;

    private ErrorWindow() {
    }

    /** Any thread except Swing's; returns when the user closes it. */
    public static void showAndWait(String headline, String message, Throwable error) {
        try {
            SwingUtilities.invokeAndWait(() -> build(headline, message, error));
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        } catch (InvocationTargetException e) {
            // The window itself failed; the error is already in the log.
        }
    }

    /** Any thread; does not wait. */
    public static void show(String headline, String message, Throwable error) {
        SwingUtilities.invokeLater(() -> build(headline, message, error));
    }

    /** For errors no code caught, outside the studio (the launcher); any thread, does not wait. */
    public static void showUnexpected(Throwable error) {
        show("Something went wrong", "Kita Studio ran into an unexpected problem. If it keeps happening, please "
                + "report it with the details below.", error);
    }

    // Modal, so showAndWait's invokeAndWait returns only once it is closed.
    private static void build(String headline, String message, Throwable error) {
        SwingLook.apply();
        JDialog dialog = new JDialog((java.awt.Frame) null, AppInfo.NAME, true);
        dialog.setIconImages(java.util.Arrays.asList(Logo.windowIcons()));
        dialog.setAlwaysOnTop(true);

        JPanel content = new JPanel(new BorderLayout(0, 12));
        content.setBorder(BorderFactory.createEmptyBorder(22, 24, 18, 24));
        content.setBackground(LaunchStyle.card());
        JPanel text = new JPanel(new BorderLayout(0, 6));
        text.setOpaque(false);
        JLabel title = new JLabel(headline);
        title.setFont(LaunchStyle.medium(16f));
        title.setForeground(LaunchStyle.ink());
        text.add(title, BorderLayout.NORTH);
        JLabel body = new JLabel("<html><body style='width:" + (WIDTH - 60) + "px'>" + escape(message)
                + "<br><br>The details are in the log: " + escape(AppLog.currentFile().toString()) + "</body></html>");
        body.setFont(LaunchStyle.regular(13f));
        body.setForeground(LaunchStyle.muted());
        text.add(body, BorderLayout.CENTER);
        content.add(text, BorderLayout.NORTH);

        String details = details(message, error);
        if (AppLog.isDebug() && error != null) {
            JTextArea trace = new JTextArea(details);
            trace.setEditable(false);
            trace.setFont(new java.awt.Font(java.awt.Font.MONOSPACED, java.awt.Font.PLAIN, 11));
            JScrollPane scroll = new JScrollPane(trace);
            scroll.setPreferredSize(new Dimension(WIDTH, 220));
            content.add(scroll, BorderLayout.CENTER);
        }

        JLabel status = new JLabel(" ");
        status.setFont(LaunchStyle.regular(12f));
        status.setForeground(LaunchStyle.muted());
        JPanel buttons = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        buttons.setOpaque(false);
        JButton copy = new JButton("Copy details");
        copy.addActionListener(event -> {
            Toolkit.getDefaultToolkit().getSystemClipboard().setContents(new StringSelection(details), null);
            status.setText("Copied.");
        });
        JButton folder = new JButton("Open log folder");
        folder.addActionListener(event -> openLogFolder(shown -> SwingUtilities.invokeLater(
                () -> status.setText(shown))));
        JButton close = new JButton("Close");
        close.addActionListener(event -> dialog.dispose());
        buttons.add(copy);
        buttons.add(folder);
        buttons.add(close);
        JPanel bottom = new JPanel(new BorderLayout());
        bottom.setOpaque(false);
        bottom.add(status, BorderLayout.WEST);
        bottom.add(buttons, BorderLayout.EAST);
        content.add(bottom, BorderLayout.SOUTH);

        dialog.setContentPane(content);
        dialog.getRootPane().setDefaultButton(close);
        dialog.pack();
        dialog.setLocationRelativeTo(null);
        dialog.setVisible(true);
    }

    /** The message, the program and system, and the stack trace: what a bug report needs. */
    static String details(String message, Throwable error) {
        StringBuilder text = new StringBuilder(message).append("\n\n")
                .append(AppInfo.NAME).append(' ').append(AppInfo.VERSION)
                .append(", ").append(System.getProperty("os.name")).append(' ').append(System.getProperty("os.version"))
                .append(", Java ").append(System.getProperty("java.version")).append('\n');
        if (error != null) {
            text.append('\n').append(AppLog.describe(error));
        }
        return text.toString();
    }

    /** Opens the log folder in the file manager on its own thread (it can block); {@code onDone} gets what to show. */
    static void openLogFolder(Consumer<String> onDone) {
        Thread opener = new Thread(() -> {
            String message = null;
            try {
                Files.createDirectories(AppLog.folder());
                Desktop.getDesktop().open(AppLog.folder().toFile());
            } catch (Exception e) {
                // Some Linux setups have no file manager Java can start.
                message = "Could not open it. The logs are in " + AppLog.folder();
            }
            onDone.accept(message == null ? "Opened." : message);
        }, "OpenLogFolder");
        opener.setDaemon(true);
        opener.start();
    }

    private static String escape(String text) {
        return text.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\n", "<br>");
    }
}
