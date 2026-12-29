/*
 * Kobyte Launcher, a fork of ATLauncher - https://github.com/Master3307/KobyteLauncher
 * Copyright (C) 2026 Korbinian Hirmer and Kobyte Launcher contributors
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
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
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
import org.freedesktop.dbus.messages.DBusSignal;
import org.freedesktop.dbus.types.UInt32;
import org.freedesktop.dbus.types.Variant;

import com.atlauncher.App;
import com.atlauncher.FileSystem;
import com.atlauncher.constants.Constants;
import com.atlauncher.data.TrayIconColour;
import com.atlauncher.evnt.manager.SettingsManager;
import com.atlauncher.evnt.manager.ThemeManager;
import com.atlauncher.gui.TrayMenu;
import com.atlauncher.managers.LogManager;

/**
 * The tray icon of Linux desktops (StatusNotifierItem). Java's own tray icon uses an old X11 protocol, whose icons
 * barely react to clicks on Wayland. The desktop draws the menu itself, from the entries of our {@link TrayMenu}.
 */
public final class LinuxTrayIcon {
    /**
     * The part of the desktop that collects the icons.
     */
    private static final String WATCHER = "org.kde.StatusNotifierWatcher";
    private static final String ITEM = "org.kde.StatusNotifierItem";
    private static final String ITEM_PATH = "/StatusNotifierItem";
    private static final String MENU_PATH = "/MenuBar";
    /**
     * The type of an entry in D-Bus's own writing: its number, its properties and the entries below it.
     */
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
            Item item = new Item(menu);
            bus.exportObject(ITEM_PATH, item);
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
            matchOtherIcons(bus, item);
            SettingsManager.addListener(() -> {
                if (item.colour != App.settings.trayIconColour) {
                    item.setColour(App.settings.trayIconColour);
                    item.announce(bus);
                    matchOtherIcons(bus, item);
                }
            });
            ThemeManager.addListener(() -> {
                item.setPicture();
                item.announce(bus);
            });
            return true;
        } catch (Throwable t) {
            LogManager.debug("No tray icon through D-Bus: " + t.getMessage());
            return false;
        }
    }

    /**
     * Tells the desktop that there is an icon.
     */
    private static void register(DBusConnection bus) throws DBusException {
        bus.getRemoteObject(WATCHER, "/StatusNotifierWatcher", StatusNotifierWatcher.class)
            .RegisterStatusNotifierItem(bus.getUniqueName());
    }

    /**
     * With the automatic colour, shows ours in colour if all the others are.
     */
    private static void matchOtherIcons(DBusConnection bus, Item item) {
        if (item.colour != TrayIconColour.AUTOMATIC) {
            return;
        }

        // in the background, because another program may take long to answer
        Thread thread = new Thread(() -> {
            if (areOthersColoured(bus) && item.colour == TrayIconColour.AUTOMATIC) {
                item.properties.put("IconName", new Variant<>(""));
                item.announce(bus);
            }
        }, "Tray icon colour");
        thread.setDaemon(true);
        thread.start();
    }

    /**
     * shortcut: looks once, after our icon appears; look again on StatusNotifierItemRegistered if that isn't enough.
     *
     * @return if there are other icons we could check and none of them is monochrome
     */
    private static boolean areOthersColoured(DBusConnection bus) {
        boolean found = false;
        try {
            List<String> items = bus.getRemoteObject(WATCHER, "/StatusNotifierWatcher", Properties.class)
                .Get(WATCHER, "RegisteredStatusNotifierItems");

            for (String item : items) {
                // a program's address, and mostly the path of its icon behind it
                int slash = item.indexOf('/');
                String owner = slash == -1 ? item : item.substring(0, slash);
                if (owner.equals(bus.getUniqueName())) {
                    continue;
                }

                Boolean monochrome = isMonochrome(bus, owner, slash == -1 ? ITEM_PATH : item.substring(slash));
                if (Boolean.TRUE.equals(monochrome)) {
                    return false;
                }
                found |= monochrome != null;
            }
        } catch (Exception e) {
            LogManager.debug("Could not look at the other tray icons: " + e.getMessage());
            return false;
        }
        return found;
    }

    /**
     * @return null if the icon doesn't tell
     */
    @SuppressWarnings("unchecked")
    private static Boolean isMonochrome(DBusConnection bus, String owner, String path) {
        try {
            String name = bus.getRemoteObject(owner, path, Properties.class).Get(ITEM, "IconName");
            if (name.endsWith("-symbolic") || name.endsWith("_mono")) {
                return true;
            }
        } catch (Exception e) {
            // many programs only have the picture
        }

        try {
            List<Object[]> pictures = bus.getRemoteObject(owner, path, Properties.class).Get(ITEM, "IconPixmap");
            return pictures.isEmpty() ? null : isMonochrome((List<Byte>) pictures.get(0)[2]);
        } catch (Exception e) {
            return null;
        }
    }

    /**
     * Small coloured parts are fine, such as the red dot for unread messages.
     */
    static boolean isMonochrome(List<Byte> argb) {
        int visible = 0;
        int coloured = 0;
        for (int i = 0; i + 3 < argb.size(); i += 4) {
            if ((argb.get(i) & 0xFF) < 128) {
                continue;
            }
            int red = argb.get(i + 1) & 0xFF;
            int green = argb.get(i + 2) & 0xFF;
            int blue = argb.get(i + 3) & 0xFF;
            visible++;
            if (Math.max(red, Math.max(green, blue)) - Math.min(red, Math.min(green, blue)) > 40) {
                coloured++;
            }
        }
        return coloured * 5 < visible;
    }

    /**
     * What we call on the desktop. The names of methods are given by the protocol, here and below.
     */
    @DBusInterfaceName(WATCHER)
    public interface StatusNotifierWatcher extends DBusInterface {
        void RegisterStatusNotifierItem(String service);
    }

    /**
     * What the desktop calls when the user does something with the icon.
     */
    @DBusInterfaceName(ITEM)
    public interface StatusNotifierItem extends DBusInterface {
        void Activate(int x, int y);

        void SecondaryActivate(int x, int y);

        void ContextMenu(int x, int y);

        void Scroll(int delta, String orientation);

        /**
         * Tells the desktop that the picture has changed.
         */
        class NewIcon extends DBusSignal {
            public NewIcon(String path) throws DBusException {
                super(path);
            }
        }
    }

    /**
     * What the desktop calls to draw the menu and to tell us what was clicked.
     */
    @DBusInterfaceName("com.canonical.dbusmenu")
    public interface DBusMenu extends DBusInterface {
        Pair<UInt32, Layout> GetLayout(int parentId, int recursionDepth, List<String> propertyNames);

        List<ItemProperties> GetGroupProperties(List<Integer> ids, List<String> propertyNames);

        Variant<?> GetProperty(int id, String name);

        void Event(int id, String eventId, Variant<?> data, UInt32 timestamp);

        boolean AboutToShow(int id);
    }

    /**
     * Two values in one answer.
     */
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

    /**
     * An entry of the menu with everything below it.
     */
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

    /**
     * The properties of an entry, without those below it.
     */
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

    /**
     * A picture as the protocol wants it: four bytes for each pixel, alpha first.
     */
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

    /**
     * An object whose properties other programs can read.
     */
    private abstract static class ExportedObject implements Properties {
        protected final Map<String, Variant<?>> properties = new ConcurrentHashMap<>();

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

    /**
     * The icon itself.
     */
    public static final class Item extends ExportedObject implements StatusNotifierItem {
        /**
         * The one-colour picture in the resources, and the name the desktop finds it by.
         */
        private static final String SYMBOL = "kobyte-launcher-symbolic";
        private static final Path SYMBOL_FOLDER = FileSystem.TEMP.resolve("tray");

        private final TrayMenu menu;
        private volatile TrayIconColour colour;

        Item(TrayMenu menu) {
            this.menu = menu;
            properties.put("Category", new Variant<>("ApplicationStatus"));
            properties.put("Id", new Variant<>("kobyte-launcher"));
            properties.put("Title", new Variant<>(Constants.LAUNCHER_NAME));
            properties.put("Status", new Variant<>("Active"));
            properties.put("ItemIsMenu", new Variant<>(false));
            properties.put("IconThemePath", new Variant<>(SYMBOL_FOLDER.toAbsolutePath().toString()));
            setColour(App.settings.trayIconColour);
            properties.put("Menu", new Variant<>(new DBusPath(MENU_PATH)));
        }

        /**
         * Follows the user's setting. Call {@link #announce} afterwards.
         */
        void setColour(TrayIconColour colour) {
            this.colour = colour;
            // the desktop gives the symbol the text colour of its panel; without a name, it takes the picture
            boolean symbol = colour == TrayIconColour.AUTOMATIC && saveSymbol();
            properties.put("IconName", new Variant<>(symbol ? SYMBOL : ""));
            setPicture();
        }

        /**
         * Draws the picture again, because the theme can change its colours.
         */
        void setPicture() {
            properties.put("IconPixmap",
                new Variant<>(Collections.singletonList(createPixmap(colour.getImage(64))), "a(iiay)"));
        }

        /**
         * The desktop can only read the symbol from a real file, not from our jar.
         */
        private static boolean saveSymbol() {
            try (InputStream symbol = App.class.getResourceAsStream("/assets/image/" + SYMBOL + ".svg")) {
                Files.createDirectories(SYMBOL_FOLDER);
                Files.copy(symbol, SYMBOL_FOLDER.resolve(SYMBOL + ".svg"), StandardCopyOption.REPLACE_EXISTING);
                return true;
            } catch (IOException e) {
                LogManager.logStackTrace("Failed to save the tray icon", e, false);
                return false;
            }
        }

        /** Makes the desktop ask for the icon again. */
        void announce(DBusConnection bus) {
            try {
                bus.sendMessage(new NewIcon(ITEM_PATH));
            } catch (DBusException e) {
                LogManager.logStackTrace("Failed to change the tray icon", e, false);
            }
        }

        private static Pixmap createPixmap(BufferedImage image) {
            int width = image.getWidth();
            int height = image.getHeight();
            ByteBuffer bytes = ByteBuffer.allocate(width * height * 4);
            bytes.asIntBuffer().put(image.getRGB(0, 0, width, height, null, 0, width));
            return new Pixmap(width, height, bytes.array());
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

    /**
     * The menu of the icon, made from the Swing menu that other systems show.
     */
    public static final class Menu extends ExportedObject implements DBusMenu {
        private final TrayMenu menu;
        // an entry's number is its place in this list, 0 is the menu itself
        private final List<Component> entries = new ArrayList<>();
        /**
         * Grows whenever the desktop has to read the entries again.
         */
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

        /**
         * The entry with this number, or the menu if the desktop asks for one that is gone.
         */
        private Component getEntry(int id) {
            return id >= 0 && id < entries.size() ? entries.get(id) : menu;
        }

        /**
         * @param depth how many levels below the entry are wanted, -1 for all
         */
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

        /**
         * The entries directly below this one.
         */
        private static Component[] getChildren(Component entry) {
            if (entry instanceof JMenu) {
                return ((JMenu) entry).getMenuComponents();
            }

            return entry instanceof JPopupMenu ? ((JPopupMenu) entry).getComponents() : new Component[0];
        }

        /**
         * What the desktop has to know to draw an entry.
         */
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

        /**
         * D-Bus calls us on its own thread, but Swing's menu may only be read on Swing's. Waits until it is done.
         */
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
