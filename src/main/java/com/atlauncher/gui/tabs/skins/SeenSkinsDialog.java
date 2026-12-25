/*
 * Kobyte Launcher, a fork of ATLauncher - https://github.com/Master3307/KobyteLauncher
 * Copyright (C) 2026 Kobyte Launcher contributors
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
package com.atlauncher.gui.tabs.skins;

import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.FlowLayout;
import java.awt.Graphics;
import java.awt.Window;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Files;
import java.text.SimpleDateFormat;
import java.util.Collections;
import java.util.Date;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import javax.swing.BorderFactory;
import javax.swing.DefaultListModel;
import javax.swing.Icon;
import javax.swing.JButton;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.ListCellRenderer;
import javax.swing.SwingConstants;
import javax.swing.SwingUtilities;

import org.mini2Dx.gettext.GetText;

import com.atlauncher.App;
import com.atlauncher.gui.components.PrimaryButton;
import com.atlauncher.gui.components.TextLines;
import com.atlauncher.skins.SeenSkins.Seen;
import com.atlauncher.skins.SkinImage;
import com.atlauncher.skins.SkinModel;

/**
 * Chooses from the skins of players the user met, see {@link com.atlauncher.skins.SeenSkins}
 */
class SeenSkinsDialog extends JDialog {
    private static final int PICTURE_WIDTH = 72;
    private static final int PICTURE_HEIGHT = 128;

    private final JList<Seen> list;
    private final Map<Seen, BufferedImage> pictures = new HashMap<>();
    private final Set<Seen> asked = new HashSet<>();
    /**
     * One picture after the other, and only those that were scrolled to
     */
    private final ExecutorService drawer = Executors.newSingleThreadExecutor(task -> {
        Thread thread = new Thread(task, "seen-skins");
        thread.setDaemon(true);
        thread.setPriority(Thread.MIN_PRIORITY);
        return thread;
    });
    private List<Seen> chosen = Collections.emptyList();

    SeenSkinsDialog(Window parent, List<Seen> skins) {
        super(parent, GetText.tr("Players You Met"), ModalityType.DOCUMENT_MODAL);
        setDefaultCloseOperation(DISPOSE_ON_CLOSE);

        DefaultListModel<Seen> model = new DefaultListModel<>();
        skins.forEach(model::addElement);
        list = new JList<>(model);
        list.setName("seenSkins");
        list.setLayoutOrientation(JList.HORIZONTAL_WRAP);
        list.setVisibleRowCount(0);
        list.setFixedCellWidth(PICTURE_WIDTH + 32);
        list.setFixedCellHeight(PICTURE_HEIGHT + 36);
        list.setCellRenderer(new Tile());

        JButton add = new PrimaryButton(GetText.tr("Add Skins"));
        add.setEnabled(false);
        list.addListSelectionListener(e -> add.setEnabled(!list.isSelectionEmpty()));
        add.addActionListener(e -> {
            chosen = list.getSelectedValuesList();
            dispose();
        });
        JButton cancel = new JButton(GetText.tr("Cancel"));
        cancel.addActionListener(e -> dispose());
        JPanel buttons = new JPanel(new FlowLayout(FlowLayout.TRAILING));
        buttons.add(cancel);
        buttons.add(add);

        TextLines about = new TextLines();
        about.setText(GetText.tr("Minecraft keeps the skins of players it showed you, the newest are first. It doesn't note whose they are. Someone made them, so ask before you share one."), 110);

        JPanel content = new JPanel(new BorderLayout(0, 8));
        content.setBorder(BorderFactory.createEmptyBorder(12, 12, 8, 12));
        content.add(about, BorderLayout.NORTH);
        JScrollPane scroller = new JScrollPane(list);
        scroller.getVerticalScrollBar().setUnitIncrement(24);
        content.add(scroller, BorderLayout.CENTER);
        content.add(buttons, BorderLayout.SOUTH);
        setContentPane(content);
        setSize(760, 560);
        setLocationRelativeTo(parent);
    }

    /**
     * Waits for the user
     */
    List<Seen> choose() {
        setVisible(true);
        drawer.shutdownNow();
        return chosen;
    }

    private BufferedImage getPicture(Seen seen) {
        BufferedImage picture = pictures.get(seen);
        if (picture == null && !drawer.isShutdown() && asked.add(seen)) {
            drawer.execute(() -> {
                try {
                    BufferedImage skin = SkinImage.read(Files.readAllBytes(seen.file));
                    BufferedImage drawn = SkinModel.drawPreview(skin, SkinImage.isSlim(skin), PICTURE_WIDTH, PICTURE_HEIGHT);
                    SwingUtilities.invokeLater(() -> {
                        pictures.put(seen, drawn);
                        list.repaint();
                    });
                } catch (IOException e) {
                    // stays empty, the game may have deleted it
                }
            });
        }
        return picture;
    }

    /**
     * One skin with the day it was seen first
     */
    private class Tile extends JLabel implements ListCellRenderer<Seen> {
        private final SimpleDateFormat format = new SimpleDateFormat(App.settings.dateFormat);
        private Seen seen;

        Tile() {
            super("", SwingConstants.CENTER);
            setHorizontalTextPosition(SwingConstants.CENTER);
            setVerticalTextPosition(SwingConstants.BOTTOM);
            setIcon(new Icon() {
                @Override
                public void paintIcon(Component c, Graphics g, int x, int y) {
                    g.drawImage(getPicture(seen), x, y, null);
                }

                @Override
                public int getIconWidth() {
                    return PICTURE_WIDTH;
                }

                @Override
                public int getIconHeight() {
                    return PICTURE_HEIGHT;
                }
            });
        }

        @Override
        public Component getListCellRendererComponent(JList<? extends Seen> list, Seen seen, int index,
            boolean isSelected, boolean hasFocus) {
            this.seen = seen;
            setText(format.format(new Date(seen.time)));
            setFont(list.getFont());
            setOpaque(isSelected);
            setBackground(list.getSelectionBackground());
            setForeground(isSelected ? list.getSelectionForeground() : list.getForeground());
            return this;
        }
    }
}
