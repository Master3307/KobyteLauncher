/*
 * ATLauncher - https://github.com/ATLauncher/ATLauncher
 * Copyright (C) 2013-2022 ATLauncher
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program. If not, see <http://www.gnu.org/licenses/>.
 */
package com.atlauncher.dbus;

import java.awt.Component;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.nio.ByteBuffer;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicReference;

import javax.swing.JMenu;
import javax.swing.JMenuItem;
import javax.swing.JPopupMenu;
import javax.swing.SwingUtilities;

import org.freedesktop.dbus.DBusPath;
import org.freedesktop.dbus.Struct;
import org.freedesktop.dbus.Tuple;
import org.freedesktop.dbus.annotations.DBusInterfaceName;
import org.freedesktop.dbus.annotations.Position;
import org.freedesktop.dbus.connections.impl.DBusConnection;
import org.freedesktop.dbus.exceptions.DBusException;
import org.freedesktop.dbus.interfaces.DBus;
import org.freedesktop.dbus.interfaces.DBusInterface;
import org.freedesktop.dbus.interfaces.Properties;
import org.freedesktop.dbus.types.UInt32;
import org.freedesktop.dbus.types.Variant;

import com.atlauncher.constants.Constants;
import com.atlauncher.gui.TrayMenu;
import com.atlauncher.managers.LogManager;
import com.atlauncher.utils.Utils;

/**
 * The tray icon of Linux desktops (StatusNotifierItem). Java's own tray icon uses an old X11 protocol, whose icons
 * barely react to clicks on Wayland. The desktop draws the menu itself, from the entries of our {@link TrayMenu}.
 */
public final class LinuxTrayIcon {
    private static final String WATCHER = "org.kde.StatusNotifierWatcher";
    private static final String ITEM_PATH = "/StatusNotifierItem";
    private static final String MENU_PATH = "/MenuBar";
    private static final String LAYOUT_SIGNATURE = "(ia{sv}av)";

    private LinuxTrayIcon() {
    }

    /**
     * @return if the desktop shows the icon. GNOME only does with an extension.
     */
    public static boolean show(TrayMenu menu) {
        try {
            // a connection of its own, because the file chooser uses the shared one
            DBusConnection bus = DBusConnection.newConnection(DBusConnection.DBusBusType.SESSION);
            bus.exportObject(ITEM_PATH, new Item(menu));
            bus.exportObject(MENU_PATH, new Menu(menu));

            // the desktop's panel can restart, and has forgotten us then
            bus.addSigHandler(DBus.NameOwnerChanged.class, signal -> {
                if (WATCHER.equals(signal.name) && !signal.newOwner.isEmpty()) {
                    try {
                        register(bus);
                    } catch (Exception e) {
                        LogManager.logStackTrace("Failed to show the tray icon again", e, false);
                    }
                }
            });

            register(bus);
            return true;
        } catch (Throwable t) {
            LogManager.debug("No tray icon through D-Bus: " + t.getMessage());
            return false;
        }
    }

    private static void register(DBusConnection bus) throws DBusException {
        bus.getRemoteObject(WATCHER, "/StatusNotifierWatcher", StatusNotifierWatcher.class)
            .RegisterStatusNotifierItem(bus.getUniqueName());
    }

    @DBusInterfaceName(WATCHER)
    public interface StatusNotifierWatcher extends DBusInterface {
        void RegisterStatusNotifierItem(String service);
    }

    @DBusInterfaceName("org.kde.StatusNotifierItem")
    public interface StatusNotifierItem extends DBusInterface {
        void Activate(int x, int y);

        void SecondaryActivate(int x, int y);

        void ContextMenu(int x, int y);

        void Scroll(int delta, String orientation);
    }

    @DBusInterfaceName("com.canonical.dbusmenu")
    public interface DBusMenu extends DBusInterface {
        Pair<UInt32, Layout> GetLayout(int parentId, int recursionDepth, List<String> propertyNames);

        List<ItemProperties> GetGroupProperties(List<Integer> ids, List<String> propertyNames);

        Variant<?> GetProperty(int id, String name);

        void Event(int id, String eventId, Variant<?> data, UInt32 timestamp);

        boolean AboutToShow(int id);
    }

    public static final class Pair<A, B> extends Tuple {
        @Position(0)
        public final A first;
        @Position(1)
        public final B second;

        public Pair(A first, B second) {
            this.first = first;
            this.second = second;
        }
    }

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

    public static final class Pixmap extends Struct {
        @Position(0)
        public final int width;
        @Position(1)
        public final int height;
        @Position(2)
        public final byte[] argb;

        public Pixmap(int width, int height, byte[] argb) {
            this.width = width;
            this.height = height;
            this.argb = argb;
        }
    }

    private abstract static class ExportedObject implements Properties {
        protected final Map<String, Variant<?>> properties = new HashMap<>();

        @Override
        @SuppressWarnings("unchecked")
        public <A> A Get(String interfaceName, String name) {
            return (A) properties.get(name);
        }

        @Override
        public <A> void Set(String interfaceName, String name, A value) {
            // the desktop can't change anything
        }

        @Override
        public Map<String, Variant<?>> GetAll(String interfaceName) {
            return properties;
        }

        @Override
        public boolean isRemote() {
            return false;
        }
    }

    public static final class Item extends ExportedObject implements StatusNotifierItem {
        private final TrayMenu menu;

        Item(TrayMenu menu) {
            this.menu = menu;
            properties.put("Category", new Variant<>("ApplicationStatus"));
            properties.put("Id", new Variant<>("kobyte-launcher"));
            properties.put("Title", new Variant<>(Constants.LAUNCHER_NAME));
            properties.put("Status", new Variant<>("Active"));
            properties.put("ItemIsMenu", new Variant<>(false));
            properties.put("IconName", new Variant<>(""));
            properties.put("IconPixmap", new Variant<>(Collections.singletonList(createPixmap(64)), "a(iiay)"));
            properties.put("Menu", new Variant<>(new DBusPath(MENU_PATH)));
        }

        private static Pixmap createPixmap(int size) {
            BufferedImage image = new BufferedImage(size, size, BufferedImage.TYPE_INT_ARGB);
            Graphics2D g = image.createGraphics();
            g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
            g.drawImage(Utils.getImage("/assets/image/icon.png"), 0, 0, size, size, null);
            g.dispose();

            ByteBuffer bytes = ByteBuffer.allocate(size * size * 4);
            bytes.asIntBuffer().put(image.getRGB(0, 0, size, size, null, 0, size));
            return new Pixmap(size, size, bytes.array());
        }

        @Override
        public void Activate(int x, int y) {
            SwingUtilities.invokeLater(menu::toggleLauncher);
        }

        @Override
        public void SecondaryActivate(int x, int y) {
            Activate(x, y);
        }

        @Override
        public void ContextMenu(int x, int y) {
            // the desktop shows the menu itself
        }

        @Override
        public void Scroll(int delta, String orientation) {
        }

        @Override
        public String getObjectPath() {
            return ITEM_PATH;
        }
    }

    public static final class Menu extends ExportedObject implements DBusMenu {
        private final TrayMenu menu;
        // an entry's number is its place in this list, 0 is the menu itself
        private final List<Component> entries = new ArrayList<>();
        private int revision = 0;

        public Menu(TrayMenu menu) {
            this.menu = menu;
            entries.add(menu);
            properties.put("Version", new Variant<>(new UInt32(3)));
            properties.put("TextDirection", new Variant<>("ltr"));
            properties.put("Status", new Variant<>("normal"));
            properties.put("IconThemePath", new Variant<>(new String[0]));
        }

        @Override
        public Pair<UInt32, Layout> GetLayout(int parentId, int recursionDepth, List<String> propertyNames) {
            AtomicReference<Layout> layout = new AtomicReference<>();
            onSwingThread(() -> {
                if (parentId == 0) {
                    menu.refresh();
                }
                layout.set(createLayout(getEntry(parentId), recursionDepth));
            });
            return new Pair<>(new UInt32(revision), layout.get());
        }

        @Override
        public List<ItemProperties> GetGroupProperties(List<Integer> ids, List<String> propertyNames) {
            List<ItemProperties> result = new ArrayList<>();
            onSwingThread(() -> ids.forEach(id -> result.add(new ItemProperties(id, describe(getEntry(id))))));
            return result;
        }

        @Override
        public Variant<?> GetProperty(int id, String name) {
            return GetGroupProperties(Collections.singletonList(id), null).get(0).properties
                .getOrDefault(name, new Variant<>(""));
        }

        @Override
        public void Event(int id, String eventId, Variant<?> data, UInt32 timestamp) {
            Component entry = getEntry(id);

            if ("clicked".equals(eventId) && entry instanceof JMenuItem) {
                SwingUtilities.invokeLater(() -> ((JMenuItem) entry).doClick(0));
            }
        }

        @Override
        public boolean AboutToShow(int id) {
            if (id == 0) {
                revision++;
            }

            // makes the desktop ask for the entries again
            return id == 0;
        }

        @Override
        public String getObjectPath() {
            return MENU_PATH;
        }

        private Component getEntry(int id) {
            return id >= 0 && id < entries.size() ? entries.get(id) : menu;
        }

        private Layout createLayout(Component entry, int depth) {
            if (!entries.contains(entry)) {
                entries.add(entry);
            }

            List<Variant<?>> children = new ArrayList<>();
            if (depth != 0) {
                for (Component child : getChildren(entry)) {
                    children.add(new Variant<>(createLayout(child, depth - 1), LAYOUT_SIGNATURE));
                }
            }

            return new Layout(entries.indexOf(entry), describe(entry), children);
        }

        private static Component[] getChildren(Component entry) {
            if (entry instanceof JMenu) {
                return ((JMenu) entry).getMenuComponents();
            }

            return entry instanceof JPopupMenu ? ((JPopupMenu) entry).getComponents() : new Component[0];
        }

        private static Map<String, Variant<?>> describe(Component entry) {
            Map<String, Variant<?>> properties = new HashMap<>();

            if (entry instanceof JMenuItem) {
                // an underscore marks the key to press
                properties.put("label", new Variant<>(((JMenuItem) entry).getText().replace("_", "__")));
                properties.put("enabled", new Variant<>(entry.isEnabled()));
                properties.put("visible", new Variant<>(entry.isVisible()));
            } else if (entry instanceof JPopupMenu.Separator) {
                properties.put("type", new Variant<>("separator"));
            }

            if (getChildren(entry).length != 0) {
                properties.put("children-display", new Variant<>("submenu"));
            }

            return properties;
        }

        private static void onSwingThread(Runnable runnable) {
            try {
                if (SwingUtilities.isEventDispatchThread()) {
                    runnable.run();
                } else {
                    SwingUtilities.invokeAndWait(runnable);
                }
            } catch (Exception e) {
                LogManager.logStackTrace("Failed to read the tray menu", e, false);
            }
        }
    }
}
