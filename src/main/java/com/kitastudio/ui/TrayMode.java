package com.kitastudio.ui;

import java.awt.AWTException;
import java.awt.GraphicsEnvironment;
import java.awt.MenuItem;
import java.awt.PopupMenu;
import java.awt.SystemTray;
import java.awt.TrayIcon;
import java.util.List;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.freedesktop.dbus.exceptions.DBusException;

/**
 * The system tray icon and its menu (Take photo, Show studio, Quit); its callbacks run on a tray thread, not the engine's.
 * Linux goes through D-Bus ({@link StatusNotifierTray}) because AWT's tray gets no clicks on KDE; AWT is the fallback.
 */
final class TrayMode {

    private static final Logger LOG = Logger.getLogger(TrayMode.class.getName());

    private final Runnable takePhoto;
    private final Runnable showStudio;
    private final Runnable quit;
    private TrayIcon trayIcon;
    private StatusNotifierTray notifier;

    TrayMode(Runnable takePhoto, Runnable showStudio, Runnable quit) {
        this.takePhoto = takePhoto;
        this.showStudio = showStudio;
        this.quit = quit;
    }

    // Not on macOS: the 3D window must own the first thread there (see Main.main).
    static boolean isSupported() {
        return !GraphicsEnvironment.isHeadless() && !isMac()
                && (SystemTray.isSupported() || isLinux() && StatusNotifierTray.isAvailable());
    }

    /** True if the icon was added. */
    boolean add() {
        if (isLinux()) {
            try {
                notifier = StatusNotifierTray.start(showStudio, List.of(
                        new StatusNotifierTray.Entry("Take photo", takePhoto),
                        new StatusNotifierTray.Entry("Show studio", showStudio),
                        new StatusNotifierTray.Entry("Quit Kita Studio", quit)),
                        new java.awt.image.BufferedImage[] {Logo.at(22), Logo.at(32), Logo.at(64)});
                return true;
            } catch (DBusException | RuntimeException e) {
                LOG.log(Level.INFO, "No D-Bus tray on this desktop, trying AWT's tray", e);
            }
        }
        return addAwtIcon();
    }

    private boolean addAwtIcon() {
        try {
            PopupMenu menu = new PopupMenu();
            menu.add(item("Take photo", takePhoto));
            menu.add(item("Show studio", showStudio));
            menu.add(item("Quit Kita Studio", quit));
            SystemTray tray = SystemTray.getSystemTray();
            TrayIcon icon = new TrayIcon(Logo.at(tray.getTrayIconSize().width), "Kita Studio", menu);
            icon.setImageAutoSize(true);
            // A click or double-click, depending on the system.
            icon.addActionListener(e -> showStudio.run());
            tray.add(icon);
            trayIcon = icon;
            return true;
        } catch (AWTException | RuntimeException e) {
            LOG.log(Level.WARNING, "Could not add the tray icon", e);
            return false;
        }
    }

    void remove() {
        if (notifier != null) {
            notifier.stop();
            notifier = null;
        }
        if (trayIcon != null) {
            SystemTray.getSystemTray().remove(trayIcon);
            trayIcon = null;
        }
    }

    void showMessage(String message, boolean error) {
        if (notifier != null) {
            notifier.showMessage(message, error);
        } else if (trayIcon != null) {
            trayIcon.displayMessage("Kita Studio", message,
                    error ? TrayIcon.MessageType.ERROR : TrayIcon.MessageType.INFO);
        }
    }

    void showHiddenNotice() {
        showMessage("Still running in the tray. Use the icon to take a photo, show the studio or quit.", false);
    }

    private static MenuItem item(String label, Runnable action) {
        MenuItem item = new MenuItem(label);
        item.addActionListener(e -> action.run());
        return item;
    }

    private static boolean isMac() {
        return System.getProperty("os.name", "").toLowerCase().startsWith("mac");
    }

    private static boolean isLinux() {
        return System.getProperty("os.name", "").toLowerCase().startsWith("linux");
    }
}
