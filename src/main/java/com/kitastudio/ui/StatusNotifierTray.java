package com.kitastudio.ui;

import java.awt.image.BufferedImage;
import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.freedesktop.dbus.Struct;
import org.freedesktop.dbus.Tuple;
import org.freedesktop.dbus.annotations.DBusBoundProperty;
import org.freedesktop.dbus.annotations.DBusInterfaceName;
import org.freedesktop.dbus.annotations.DBusMemberName;
import org.freedesktop.dbus.annotations.Position;
import org.freedesktop.dbus.connections.impl.DBusConnection;
import org.freedesktop.dbus.connections.impl.DBusConnectionBuilder;
import org.freedesktop.dbus.exceptions.DBusException;
import org.freedesktop.dbus.interfaces.DBus;
import org.freedesktop.dbus.interfaces.DBusInterface;
import org.freedesktop.dbus.types.UInt32;
import org.freedesktop.dbus.types.Variant;

/**
 * The tray icon on Linux through D-Bus (StatusNotifierItem for the icon, dbusmenu for its menu).
 * KDE Plasma bridges AWT's old XEmbed tray icons badly: they show but get no clicks, so AWT's TrayIcon cannot be used there.
 * D-Bus calls arrive on dbus-java's own threads; the actions only enqueue work (AGENTS rule 4).
 */
public final class StatusNotifierTray {

    private static final Logger LOG = Logger.getLogger(StatusNotifierTray.class.getName());

    private static final String WATCHER = "org.kde.StatusNotifierWatcher";
    private static final String ITEM_PATH = "/StatusNotifierItem";
    private static final String MENU_PATH = "/MenuBar";
    private static final String NOTIFICATIONS = "org.freedesktop.Notifications";

    private static Boolean available;

    private final DBusConnection connection;

    private StatusNotifierTray(DBusConnection connection) {
        this.connection = connection;
    }

    /** One menu entry; its action runs when the entry is clicked. */
    public record Entry(String label, Runnable action) {
    }

    /** True if a desktop is listening for tray icons on D-Bus (checked once). */
    static synchronized boolean isAvailable() {
        if (available == null) {
            try (DBusConnection probe = DBusConnectionBuilder.forSessionBus().withShared(false).build()) {
                DBus bus = probe.getRemoteObject("org.freedesktop.DBus", "/org/freedesktop/DBus", DBus.class, false);
                available = bus.NameHasOwner(WATCHER);
            } catch (DBusException | IOException | RuntimeException e) {
                LOG.log(Level.FINE, "No D-Bus session for a tray icon", e);
                available = false;
            }
        }
        return available;
    }

    /** Shows the icon; {@code activate} runs on a plain click. Throws if the desktop has no tray watcher. */
    static StatusNotifierTray start(Runnable activate, List<Entry> entries, BufferedImage[] icons)
            throws DBusException {
        DBusConnection connection = DBusConnectionBuilder.forSessionBus().withShared(false).build();
        try {
            // The watcher looks for /StatusNotifierItem on this name. A sandbox may refuse the well-known name;
            // the connection's own name works as well.
            String busName = "org.kde.StatusNotifierItem-" + ProcessHandle.current().pid() + "-1";
            try {
                connection.requestBusName(busName);
            } catch (DBusException | RuntimeException e) {
                LOG.log(Level.FINE, "Could not own " + busName + ", using the connection's name", e);
                busName = connection.getUniqueName();
            }
            connection.exportObject(ITEM_PATH, new ItemObject(activate, pixmaps(icons)));
            connection.exportObject(MENU_PATH, new MenuObject(entries));
            Watcher watcher = connection.getRemoteObject(WATCHER, "/StatusNotifierWatcher", Watcher.class, false);
            watcher.registerItem(busName);
            return new StatusNotifierTray(connection);
        } catch (DBusException | RuntimeException e) {
            connection.disconnect();
            throw e;
        }
    }

    /** A desktop notification; there is no balloon on this kind of tray icon. */
    void showMessage(String message, boolean error) {
        Thread.startVirtualThread(() -> {
            try {
                Notifications notifications = connection.getRemoteObject(NOTIFICATIONS,
                        "/org/freedesktop/Notifications", Notifications.class, false);
                notifications.notify("Kita Studio", new UInt32(0), error ? "dialog-error" : "camera-photo",
                        "Kita Studio", message, List.of(), new HashMap<String, Variant<?>>(), error ? 0 : 5000);
            } catch (DBusException | RuntimeException e) {
                LOG.log(Level.FINE, "Could not show a notification", e);
            }
        });
    }

    /** Takes the icon off the tray; its bus name goes away with the connection. */
    void stop() {
        connection.disconnect();
    }

    private static Pixmap[] pixmaps(BufferedImage[] icons) {
        List<Pixmap> list = new ArrayList<>();
        for (BufferedImage image : icons) {
            int width = image.getWidth();
            int height = image.getHeight();
            // ARGB, one byte per channel, most significant byte first.
            byte[] data = new byte[width * height * 4];
            int at = 0;
            for (int y = 0; y < height; y++) {
                for (int x = 0; x < width; x++) {
                    int argb = image.getRGB(x, y);
                    data[at++] = (byte) (argb >>> 24);
                    data[at++] = (byte) (argb >>> 16);
                    data[at++] = (byte) (argb >>> 8);
                    data[at++] = (byte) argb;
                }
            }
            list.add(new Pixmap(width, height, data));
        }
        return list.toArray(new Pixmap[0]);
    }

    // ---- org.kde.StatusNotifierItem ------------------------------------------------------------

    /** The icon's properties and clicks (the StatusNotifierItem specification). */
    @DBusInterfaceName("org.kde.StatusNotifierItem")
    public interface Item extends DBusInterface {
        @DBusBoundProperty(name = "Category")
        String getCategory();

        @DBusBoundProperty(name = "Id")
        String getId();

        @DBusBoundProperty(name = "Title")
        String getTitle();

        @DBusBoundProperty(name = "Status")
        String getStatus();

        @DBusBoundProperty(name = "WindowId")
        int getWindowId();

        @DBusBoundProperty(name = "IconName")
        String getIconName();

        // An array, not a List: introspection reads the raw type and would call a List "av".
        @DBusBoundProperty(name = "IconPixmap")
        Pixmap[] getIconPixmap();

        @DBusBoundProperty(name = "ItemIsMenu")
        boolean getItemIsMenu();

        @DBusBoundProperty(name = "Menu")
        org.freedesktop.dbus.DBusPath getMenu();

        @DBusMemberName("Activate")
        void activate(int x, int y);

        @DBusMemberName("SecondaryActivate")
        void secondaryActivate(int x, int y);

        @DBusMemberName("ContextMenu")
        void contextMenu(int x, int y);

        @DBusMemberName("Scroll")
        void scroll(int delta, String orientation);

        // Plasma sends this before every click; without the method it logs an error.
        @DBusMemberName("ProvideXdgActivationToken")
        void provideXdgActivationToken(String token);
    }

    /** One icon size: width, height and ARGB bytes. */
    public static final class Pixmap extends Struct {
        @Position(0)
        public final int width;
        @Position(1)
        public final int height;
        @Position(2)
        public final byte[] data;

        public Pixmap(int width, int height, byte[] data) {
            this.width = width;
            this.height = height;
            this.data = data;
        }
    }

    private static final class ItemObject implements Item {
        private final Runnable activate;
        private final Pixmap[] pixmaps;

        ItemObject(Runnable activate, Pixmap[] pixmaps) {
            this.activate = activate;
            this.pixmaps = pixmaps;
        }

        @Override
        public String getObjectPath() {
            return ITEM_PATH;
        }

        @Override
        public String getCategory() {
            return "ApplicationStatus";
        }

        @Override
        public String getId() {
            return "kitastudio";
        }

        @Override
        public String getTitle() {
            return "Kita Studio";
        }

        @Override
        public String getStatus() {
            return "Active";
        }

        @Override
        public int getWindowId() {
            return 0;
        }

        @Override
        public String getIconName() {
            return "";
        }

        @Override
        public Pixmap[] getIconPixmap() {
            return pixmaps;
        }

        @Override
        public boolean getItemIsMenu() {
            return false;
        }

        @Override
        public org.freedesktop.dbus.DBusPath getMenu() {
            return new org.freedesktop.dbus.DBusPath(MENU_PATH);
        }

        @Override
        public void activate(int x, int y) {
            LOG.fine("Tray: icon clicked");
            activate.run();
        }

        @Override
        public void secondaryActivate(int x, int y) {
            activate(x, y);
        }

        @Override
        public void contextMenu(int x, int y) {
            // Plasma shows the dbusmenu itself.
        }

        @Override
        public void scroll(int delta, String orientation) {
        }

        @Override
        public void provideXdgActivationToken(String token) {
        }
    }

    // ---- com.canonical.dbusmenu ----------------------------------------------------------------

    /** The menu behind the icon: a flat list under the root item 0 (the dbusmenu specification). */
    @DBusInterfaceName("com.canonical.dbusmenu")
    public interface Menu extends DBusInterface {
        @DBusBoundProperty(name = "Version")
        UInt32 getVersion();

        @DBusBoundProperty(name = "TextDirection")
        String getTextDirection();

        @DBusBoundProperty(name = "Status")
        String getStatus();

        @DBusBoundProperty(name = "IconThemePath")
        String[] getIconThemePath();

        @DBusMemberName("GetLayout")
        LayoutReply<UInt32, Layout> getLayout(int parentId, int recursionDepth, List<String> propertyNames);

        @DBusMemberName("GetGroupProperties")
        List<ItemProperties> getGroupProperties(List<Integer> ids, List<String> propertyNames);

        @DBusMemberName("GetProperty")
        Variant<?> getProperty(int id, String name);

        @DBusMemberName("Event")
        void event(int id, String eventId, Variant<?> data, UInt32 timestamp);

        @DBusMemberName("AboutToShow")
        boolean aboutToShow(int id);
    }

    /** A menu item with its children: (ia{sv}av). */
    public static final class Layout extends Struct {
        @Position(0)
        public final int id;
        @Position(1)
        public final Map<String, Variant<?>> properties;
        @Position(2)
        public final List<Variant<?>> children;

        public Layout(int id, Map<String, Variant<?>> properties, List<Variant<?>> children) {
            this.id = id;
            this.properties = properties;
            this.children = children;
        }
    }

    /** The answer to GetLayout: the revision and the layout. Generic, or dbus-java cannot send it. */
    public static final class LayoutReply<R, L> extends Tuple {
        @Position(0)
        public final R revision;
        @Position(1)
        public final L layout;

        public LayoutReply(R revision, L layout) {
            this.revision = revision;
            this.layout = layout;
        }
    }

    /** One item's properties: (ia{sv}). */
    public static final class ItemProperties extends Struct {
        @Position(0)
        public final int id;
        @Position(1)
        public final Map<String, Variant<?>> properties;

        public ItemProperties(int id, Map<String, Variant<?>> properties) {
            this.id = id;
            this.properties = properties;
        }
    }

    private static final class MenuObject implements Menu {
        private final List<Entry> entries;

        MenuObject(List<Entry> entries) {
            this.entries = entries;
        }

        @Override
        public String getObjectPath() {
            return MENU_PATH;
        }

        @Override
        public UInt32 getVersion() {
            return new UInt32(3);
        }

        @Override
        public String getTextDirection() {
            return "ltr";
        }

        @Override
        public String getStatus() {
            return "normal";
        }

        @Override
        public String[] getIconThemePath() {
            return new String[0];
        }

        // Item ids are the entry's place in the list plus one; 0 is the root.
        @Override
        public LayoutReply<UInt32, Layout> getLayout(int parentId, int recursionDepth, List<String> propertyNames) {
            List<Variant<?>> children = new ArrayList<>();
            if (parentId == 0 && recursionDepth != 0) {
                for (int i = 0; i < entries.size(); i++) {
                    Layout item = new Layout(i + 1, itemProperties(i), new ArrayList<>());
                    children.add(new Variant<>(item, "(ia{sv}av)"));
                }
            }
            Map<String, Variant<?>> properties = parentId == 0 ? rootProperties() : itemProperties(parentId - 1);
            return new LayoutReply<>(new UInt32(1), new Layout(parentId, properties, children));
        }

        @Override
        public List<ItemProperties> getGroupProperties(List<Integer> ids, List<String> propertyNames) {
            List<ItemProperties> list = new ArrayList<>();
            if (ids.isEmpty()) {
                list.add(new ItemProperties(0, rootProperties()));
                for (int i = 0; i < entries.size(); i++) {
                    list.add(new ItemProperties(i + 1, itemProperties(i)));
                }
                return list;
            }
            for (int id : ids) {
                if (id == 0) {
                    list.add(new ItemProperties(0, rootProperties()));
                } else if (id <= entries.size()) {
                    list.add(new ItemProperties(id, itemProperties(id - 1)));
                }
            }
            return list;
        }

        @Override
        public Variant<?> getProperty(int id, String name) {
            Map<String, Variant<?>> properties = id == 0 ? rootProperties() : itemProperties(id - 1);
            Variant<?> value = properties.get(name);
            return value != null ? value : new Variant<>("");
        }

        @Override
        public void event(int id, String eventId, Variant<?> data, UInt32 timestamp) {
            if ("clicked".equals(eventId) && id >= 1 && id <= entries.size()) {
                Entry entry = entries.get(id - 1);
                LOG.fine("Tray: " + entry.label());
                entry.action().run();
            }
        }

        @Override
        public boolean aboutToShow(int id) {
            return false;
        }

        private Map<String, Variant<?>> rootProperties() {
            Map<String, Variant<?>> properties = new HashMap<>();
            properties.put("children-display", new Variant<>("submenu"));
            return properties;
        }

        private Map<String, Variant<?>> itemProperties(int index) {
            Map<String, Variant<?>> properties = new HashMap<>();
            properties.put("label", new Variant<>(entries.get(index).label()));
            properties.put("enabled", new Variant<>(true));
            properties.put("visible", new Variant<>(true));
            return properties;
        }
    }

    // ---- the desktop's side --------------------------------------------------------------------

    /** The desktop's list of tray icons. */
    @DBusInterfaceName("org.kde.StatusNotifierWatcher")
    public interface Watcher extends DBusInterface {
        @DBusMemberName("RegisterStatusNotifierItem")
        void registerItem(String service);
    }

    /** The desktop's notification service. */
    @DBusInterfaceName("org.freedesktop.Notifications")
    public interface Notifications extends DBusInterface {
        @DBusMemberName("Notify")
        UInt32 notify(String appName, UInt32 replacesId, String icon, String summary, String body,
                List<String> actions, Map<String, Variant<?>> hints, int timeout);
    }
}
