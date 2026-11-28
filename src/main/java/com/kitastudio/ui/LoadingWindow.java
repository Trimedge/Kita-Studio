package com.kitastudio.ui;

import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Dimension;
import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.ImageIcon;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JProgressBar;
import javax.swing.JWindow;
import javax.swing.SwingUtilities;

/** Shown from the launcher's choice until the studio's first frame, covering the engine's blank start-up window. */
public final class LoadingWindow {

    private static final Dimension SIZE = new Dimension(360, 220);

    // Swing's thread only.
    private JWindow window;
    private JLabel status;

    private LoadingWindow() {
    }

    /** Any thread. */
    public static LoadingWindow show(String message) {
        LoadingWindow loading = new LoadingWindow();
        SwingUtilities.invokeLater(() -> loading.build(message));
        return loading;
    }

    /** Any thread; the engine thread calls it as start-up moves on. */
    public void setStatus(String message) {
        SwingUtilities.invokeLater(() -> {
            if (status != null) {
                status.setText(message);
            }
        });
    }

    /** Any thread; safe to call more than once. */
    public void close() {
        SwingUtilities.invokeLater(() -> {
            if (window != null) {
                window.dispose();
                window = null;
            }
        });
    }

    private void build(String message) {
        SwingLook.apply();
        JPanel content = new JPanel();
        content.setLayout(new BoxLayout(content, BoxLayout.Y_AXIS));
        content.setBackground(LaunchStyle.card());
        content.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(LaunchStyle.soft()),
                BorderFactory.createEmptyBorder(28, 32, 28, 32)));

        JLabel logo = centred(new JLabel(new ImageIcon(Logo.at(56))));
        JLabel title = centred(new JLabel("Kita Studio"));
        title.setFont(LaunchStyle.medium(18f));
        title.setForeground(LaunchStyle.ink());
        status = centred(new JLabel(message));
        status.setFont(LaunchStyle.regular(13f));
        status.setForeground(LaunchStyle.muted());
        JProgressBar bar = new JProgressBar();
        bar.setIndeterminate(true);
        bar.setForeground(LaunchStyle.accent());
        bar.setMaximumSize(new Dimension(Integer.MAX_VALUE, 6));
        bar.setAlignmentX(Component.CENTER_ALIGNMENT);

        content.add(logo);
        content.add(Box.createVerticalStrut(12));
        content.add(title);
        content.add(Box.createVerticalStrut(4));
        content.add(status);
        content.add(Box.createVerticalStrut(20));
        content.add(bar);

        window = new JWindow();
        window.getContentPane().add(content, BorderLayout.CENTER);
        window.setIconImages(java.util.Arrays.asList(Logo.windowIcons()));
        // The engine's window opens while this is up and would otherwise cover it.
        window.setAlwaysOnTop(true);
        window.setSize(SIZE);
        window.setLocationRelativeTo(null);
        window.setVisible(true);
    }

    private static JLabel centred(JLabel label) {
        label.setAlignmentX(Component.CENTER_ALIGNMENT);
        return label;
    }
}
