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
package com.atlauncher.gui.tabs;

import java.awt.BorderLayout;
import java.awt.CardLayout;
import java.awt.Dimension;
import java.awt.GridBagLayout;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

import javax.swing.BorderFactory;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.SwingUtilities;
import javax.swing.table.AbstractTableModel;
import javax.swing.table.TableRowSorter;

import org.mini2Dx.gettext.GetText;

import com.atlauncher.compat.VersionRange;
import com.atlauncher.gui.PackImporter;
import com.atlauncher.gui.components.CheckTable;
import com.atlauncher.gui.components.Page;
import com.atlauncher.gui.components.PrimaryButton;
import com.atlauncher.gui.components.SectionHeader;
import com.atlauncher.gui.components.TextLines;
import com.atlauncher.gui.dialogs.ATLauncherImportDialog;
import com.atlauncher.gui.panels.HierarchyPanel;
import com.atlauncher.packs.FoundPack;
import com.atlauncher.packs.OtherLaunchers;

/**
 * The instances of other launchers on this computer, to import one or more of them. The originals stay as they are.
 */
public class OtherLaunchersTab extends HierarchyPanel {
    private static final int MINECRAFT_COLUMN = 2;

    private final List<FoundPack> packs = new ArrayList<>();
    private final List<String> launchers = new ArrayList<>();
    private CheckTable table;
    private JButton importButton;
    private JPanel cards;
    private JLabel message;

    public OtherLaunchersTab() {
        super(new BorderLayout());
        setName("otherLaunchersPanel");
    }

    @Override
    protected void createViewModel() {}

    @Override
    protected void onShow() {
        table = new CheckTable(new FoundPacks());
        table.setName("foundPacks");
        int[] widths = { 36, 360, 110, 110, 180 };
        for (int i = 0; i < widths.length; i++) {
            table.getColumnModel().getColumn(i).setPreferredWidth(widths[i]);
        }

        importButton = new PrimaryButton(GetText.tr("Import"));
        table.getSelectionModel().addListSelectionListener(e -> showCount());
        importButton.addActionListener(e -> PackImporter.importFound(this,
            IntStream.of(table.getSelectedRows()).mapToObj(row -> packs.get(table.convertRowIndexToModel(row)))
                .collect(Collectors.toList())));

        TextLines hint = new TextLines();
        hint.setBorder(BorderFactory.createEmptyBorder(8, 5, 8, 5));
        hint.setText(GetText.tr("Instances of other launchers on this computer. Importing copies them, the originals stay as they are."), Page.MAX_WIDTH - 40);
        JPanel top = new JPanel();
        top.setLayout(new BoxLayout(top, BoxLayout.PAGE_AXIS));
        SectionHeader header = new SectionHeader(GetText.tr("Other Launchers"));
        header.setAlignmentX(LEFT_ALIGNMENT);
        hint.setAlignmentX(LEFT_ALIGNMENT);
        top.add(header);
        top.add(hint);

        // ATLauncher's files are like ours, so more than its instances can be taken over
        JButton atLauncherButton = new JButton(GetText.tr("Import from ATLauncher") + "...");
        atLauncherButton.addActionListener(e -> ATLauncherImportDialog.open(this));
        JPanel bottom = new JPanel(new BorderLayout());
        bottom.setBorder(BorderFactory.createEmptyBorder(8, 5, 8, 0));
        bottom.add(atLauncherButton, BorderLayout.LINE_START);
        bottom.add(importButton, BorderLayout.LINE_END);

        message = new JLabel(GetText.tr("Looking for instances") + "...");
        JPanel middle = new JPanel(new GridBagLayout());
        middle.add(message);
        cards = new JPanel(new CardLayout());
        cards.add(middle, "message");
        JPanel list = new JPanel(new BorderLayout());
        list.setBorder(BorderFactory.createEmptyBorder(0, 5, 0, 0));
        list.add(new JScrollPane(table), BorderLayout.CENTER);
        cards.add(list, "list");

        JPanel page = new JPanel(new BorderLayout());
        page.setMaximumSize(new Dimension(Page.MAX_WIDTH, Integer.MAX_VALUE));
        page.add(top, BorderLayout.NORTH);
        page.add(cards, BorderLayout.CENTER);
        page.add(bottom, BorderLayout.SOUTH);
        JPanel space = new JPanel();
        space.setLayout(new BoxLayout(space, BoxLayout.LINE_AXIS));
        space.setBorder(BorderFactory.createEmptyBorder(0, 7, 0, 7));
        space.add(page);
        add(space, BorderLayout.CENTER);

        showCount();
        find();
    }

    /**
     * Each time the page opens, because the other launchers can have changed something meanwhile
     */
    private void find() {
        CheckTable shown = table;
        new Thread(() -> {
            Map<String, List<FoundPack>> found = OtherLaunchers.find();
            SwingUtilities.invokeLater(() -> {
                if (table == shown) {
                    show(found);
                }
            });
        }).start();
    }

    /**
     * @param found the instances of each launcher, by its name
     */
    private void show(Map<String, List<FoundPack>> found) {
        packs.clear();
        launchers.clear();
        found.forEach((launcher, instances) -> instances.forEach(pack -> {
            packs.add(pack);
            launchers.add(launcher);
        }));
        message.setText(GetText.tr("No other launcher with instances was found. You can still choose a folder."));

        TableRowSorter<FoundPacks> sorter = new TableRowSorter<>((FoundPacks) table.getModel());
        sorter.setSortable(CheckTable.CHECK_COLUMN, false);
        sorter.setComparator(CheckTable.NAME_COLUMN, String.CASE_INSENSITIVE_ORDER);
        sorter.setComparator(MINECRAFT_COLUMN, (Comparator<String>) VersionRange::compareMaven);
        table.setRowSorter(sorter);
        ((CardLayout) cards.getLayout()).show(cards, packs.isEmpty() ? "message" : "list");
        table.requestFocusInWindow();
    }

    private void showCount() {
        int count = table.getSelectedRowCount();
        importButton.setEnabled(count > 0);
        // #. {0} is how many instances are chosen
        importButton.setText(count == 0 ? GetText.tr("Import") : GetText.tr("Import {0}", count));
    }

    @Override
    protected void onDestroy() {
        removeAll();
        table = null;
        importButton = null;
        cards = null;
        message = null;
    }

    private class FoundPacks extends AbstractTableModel {
        private final String[] columns = { "", GetText.tr("Name"), GetText.tr("Minecraft"), GetText.tr("Loader"),
            GetText.tr("Launcher") };

        @Override
        public int getRowCount() {
            return packs.size();
        }

        @Override
        public int getColumnCount() {
            return columns.length;
        }

        @Override
        public String getColumnName(int column) {
            return columns[column];
        }

        @Override
        public Class<?> getColumnClass(int column) {
            return column == CheckTable.CHECK_COLUMN ? Boolean.class : String.class;
        }

        @Override
        public Object getValueAt(int row, int column) {
            FoundPack pack = packs.get(row);
            switch (column) {
                case CheckTable.CHECK_COLUMN:
                    return null; // the table knows
                case CheckTable.NAME_COLUMN:
                    return pack.name;
                case MINECRAFT_COLUMN:
                    return pack.minecraft;
                case 3:
                    return pack.getLoaderName();
                default:
                    return launchers.get(row);
            }
        }
    }
}
