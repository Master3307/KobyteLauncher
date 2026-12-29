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
package com.atlauncher.gui.dialogs;

import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.Window;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.io.IOException;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Date;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import javax.swing.DefaultListCellRenderer;
import javax.swing.DefaultListModel;
import javax.swing.ImageIcon;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JScrollPane;
import javax.swing.JTabbedPane;
import javax.swing.ListSelectionModel;
import javax.swing.SwingConstants;
import javax.swing.SwingUtilities;

import org.mini2Dx.gettext.GetText;

import com.atlauncher.App;
import com.atlauncher.data.Instance;
import com.atlauncher.managers.InstanceManager;
import com.atlauncher.managers.LogManager;
import com.atlauncher.utils.OS;
import com.atlauncher.utils.ThumbnailCache;

/**
 * The worlds and screenshots of all instances, the newest first. A double click opens them.
 */
public class WorldsDialog extends JDialog {
    private static final int PICTURE_WIDTH = 200;
    private static final int PICTURE_HEIGHT = 113;

    /**
     * Reads one picture after the other, the newest first
     */
    private final ExecutorService loader = Executors.newSingleThreadExecutor();

    /**
     * A world or a screenshot
     */
    private static final class Item {
        private final Path path;
        private final String text;
        private final long time;
        private ImageIcon picture;

        private Item(Path path, String instance, long time) {
            this.path = path;
            this.time = time;
            // the names come from other people too, so the list shows them as plain text
            this.text = path.getFileName() + " (" + instance + ", "
                + new SimpleDateFormat(App.settings.dateFormat).format(new Date(time)) + ")";
        }
    }

    public WorldsDialog(Window parent) {
        super(parent, GetText.tr("Worlds and Screenshots"), ModalityType.DOCUMENT_MODAL);
        setDefaultCloseOperation(DISPOSE_ON_CLOSE);

        DefaultListModel<Item> worlds = new DefaultListModel<>();
        DefaultListModel<Item> screenshots = new DefaultListModel<>();
        // a world's folder doesn't change when it's played, its level.dat does
        find("saves", "*", "level.dat").forEach(worlds::addElement);
        find("screenshots", "*.png", "").forEach(screenshots::addElement);

        JList<Item> pictures = createList(screenshots);
        pictures.setLayoutOrientation(JList.HORIZONTAL_WRAP);
        pictures.setVisibleRowCount(-1);
        pictures.setFixedCellWidth(PICTURE_WIDTH + 20);
        pictures.setFixedCellHeight(PICTURE_HEIGHT + 40);

        JTabbedPane tabs = new JTabbedPane();
        tabs.addTab(GetText.tr("Worlds ({0})", worlds.size()), new JScrollPane(createList(worlds)));
        tabs.addTab(GetText.tr("Screenshots ({0})", screenshots.size()), new JScrollPane(pictures));
        add(tabs, BorderLayout.CENTER);

        for (int i = 0; i < screenshots.size(); i++) {
            Item item = screenshots.get(i);
            loader.execute(() -> loadPicture(item, pictures));
        }

        setSize(new Dimension(740, 520));
        setLocationRelativeTo(parent);
    }

    @Override
    public void dispose() {
        loader.shutdownNow();
        super.dispose();
    }

    /**
     * @param dated the file in it whose date counts, empty for its own
     */
    private static List<Item> find(String folder, String glob, String dated) {
        List<Item> items = new ArrayList<>();
        for (Instance instance : InstanceManager.getInstances()) {
            Path directory = instance.getRoot().resolve(folder);
            if (!Files.isDirectory(directory)) {
                continue;
            }

            try (DirectoryStream<Path> paths = Files.newDirectoryStream(directory, glob)) {
                for (Path path : paths) {
                    Path file = path.resolve(dated);
                    if (Files.exists(file)) {
                        items.add(new Item(path, instance.launcher.name, file.toFile().lastModified()));
                    }
                }
            } catch (IOException e) {
                LogManager.logStackTrace("Couldn't list " + directory, e);
            }
        }

        items.sort(Comparator.comparingLong((Item item) -> item.time).reversed());
        return items;
    }

    private static void loadPicture(Item item, JList<Item> list) {
        try {
            ImageIcon picture = ThumbnailCache.load(item.path, PICTURE_WIDTH, PICTURE_HEIGHT);
            SwingUtilities.invokeLater(() -> {
                item.picture = picture;
                list.repaint();
            });
        } catch (IOException | RuntimeException e) {
            LogManager.logStackTrace("Couldn't show " + item.path, e, false);
        }
    }

    private static JList<Item> createList(DefaultListModel<Item> items) {
        JList<Item> list = new JList<>(items);
        list.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        list.setCellRenderer(new DefaultListCellRenderer() {
            {
                putClientProperty("html.disable", true);
            }

            @Override
            public JLabel getListCellRendererComponent(JList<?> parent, Object value, int index, boolean selected,
                boolean focused) {
                Item item = (Item) value;
                super.getListCellRendererComponent(parent, item.text, index, selected, focused);
                setToolTipText(item.text);
                if (parent.getLayoutOrientation() == JList.HORIZONTAL_WRAP) {
                    setIcon(item.picture);
                    setHorizontalAlignment(SwingConstants.CENTER);
                    setHorizontalTextPosition(SwingConstants.CENTER);
                    setVerticalTextPosition(SwingConstants.BOTTOM);
                }
                return this;
            }
        });
        list.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
                if (e.getClickCount() == 2 && list.getSelectedValue() != null) {
                    Path path = list.getSelectedValue().path;
                    if (Files.isDirectory(path)) {
                        OS.openFileExplorer(path);
                    } else {
                        OS.openFile(path);
                    }
                }
            }
        });
        return list;
    }
}
