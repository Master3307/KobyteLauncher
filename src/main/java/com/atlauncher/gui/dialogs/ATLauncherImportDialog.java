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
import java.awt.CardLayout;
import java.awt.Component;
import java.awt.FlowLayout;
import java.awt.GridBagLayout;
import java.awt.Window;
import java.io.IOException;
import java.io.InterruptedIOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.SwingUtilities;
import javax.swing.table.AbstractTableModel;

import org.mini2Dx.gettext.GetText;

import com.atlauncher.App;
import com.atlauncher.data.Language;
import com.atlauncher.evnt.manager.SettingsManager;
import com.atlauncher.evnt.manager.ThemeManager;
import com.atlauncher.gui.components.CheckTable;
import com.atlauncher.gui.components.PrimaryButton;
import com.atlauncher.gui.components.TextLines;
import com.atlauncher.managers.DialogManager;
import com.atlauncher.managers.LogManager;
import com.atlauncher.packs.ATLauncherImport;
import com.atlauncher.packs.ATLauncherImport.Item;
import com.atlauncher.utils.FilePicker;
import com.atlauncher.utils.FileProgress;
import com.atlauncher.utils.WindowUtils;
import com.formdev.flatlaf.FlatLaf;

/**
 * Lists the settings, instances, servers and backups of an ATLauncher, to choose which of them to copy. Nothing is
 * chosen at first, because the instances alone can be many gigabytes.
 */
public class ATLauncherImportDialog extends JDialog {
    private static final int WIDTH = 720;

    private final List<Item> items = new ArrayList<>();
    private final Items model = new Items();
    private final CheckTable table = new CheckTable(model);
    private final JButton importButton = new PrimaryButton(GetText.tr("Import"));
    private final JPanel cards = new JPanel(new CardLayout());
    private final JLabel message = new JLabel();
    private final TextLines hint = new TextLines();
    /**
     * Another folder may be chosen while one is still being read
     */
    private volatile Thread reader;

    public ATLauncherImportDialog(Window parent) {
        super(parent, GetText.tr("Import from ATLauncher"), ModalityType.DOCUMENT_MODAL);
        setDefaultCloseOperation(DISPOSE_ON_CLOSE);

        table.setName("atLauncherItems");
        int[] widths = { 36, 280, 300, 90 };
        for (int i = 0; i < widths.length; i++) {
            table.getColumnModel().getColumn(i).setPreferredWidth(widths[i]);
        }
        table.getSelectionModel().addListSelectionListener(e -> showCount());

        JButton folderButton = new JButton(GetText.tr("Other Folder") + "...");
        folderButton.addActionListener(e -> chooseFolder());
        importButton.addActionListener(e -> importChosen());

        hint.setBorder(BorderFactory.createEmptyBorder(10, 10, 10, 10));
        JPanel middle = new JPanel(new GridBagLayout());
        middle.add(message);
        cards.add(middle, "message");
        cards.add(new JScrollPane(table), "list");
        JPanel bottom = new JPanel(new BorderLayout());
        bottom.setBorder(BorderFactory.createEmptyBorder(8, 10, 8, 10));
        bottom.add(folderButton, BorderLayout.LINE_START);
        JPanel right = new JPanel(new FlowLayout(FlowLayout.TRAILING, 0, 0));
        right.add(importButton);
        bottom.add(right, BorderLayout.CENTER);
        add(hint, BorderLayout.NORTH);
        add(cards, BorderLayout.CENTER);
        add(bottom, BorderLayout.SOUTH);

        showCount();
        List<Path> folders = ATLauncherImport.findFolders();
        if (folders.isEmpty()) {
            showHint(null);
            message.setText(GetText.tr("No ATLauncher was found in the usual places. Choose its folder."));
        } else {
            read(folders.get(0));
        }

        getRootPane().setDefaultButton(importButton);
        WindowUtils.closeOnEscape(this);
        setSize(WIDTH, 560);
        setLocationRelativeTo(parent);
    }

    @Override
    public void dispose() {
        reader = null;
        super.dispose();
    }

    private void showHint(Path folder) {
        String text = GetText.tr("Everything is copied, ATLauncher's folder stays as it is. Close ATLauncher and its games first. Accounts can't be taken over.");
        hint.setText(folder == null ? text : text + "\n" + folder, WIDTH - 40);
    }

    private void chooseFolder() {
        List<Path> chosen = FilePicker.open(this, true);
        if (chosen.isEmpty()) {
            return;
        }
        if (ATLauncherImport.isATLauncher(chosen.get(0))) {
            read(chosen.get(0));
        } else {
            DialogManager.okDialog().setParent(this).setTitle(getTitle())
                .setContent(GetText.tr("This isn't ATLauncher's folder. It's the one with the folders \"instances\" and \"configs\"."))
                .setType(DialogManager.ERROR).show();
        }
    }

    private void read(Path folder) {
        items.clear();
        model.fireTableDataChanged();
        showHint(folder);
        message.setText(GetText.tr("Reading") + "...");
        ((CardLayout) cards.getLayout()).show(cards, "message");

        Thread thread = new Thread(() -> {
            List<Item> found = ATLauncherImport.read(folder);
            Thread current = Thread.currentThread();
            SwingUtilities.invokeLater(() -> {
                if (reader == current) {
                    items.addAll(found);
                    model.fireTableDataChanged();
                    message.setText(GetText.tr("There is nothing to import in this folder."));
                    ((CardLayout) cards.getLayout()).show(cards, found.isEmpty() ? "message" : "list");
                    table.requestFocusInWindow();
                }
            });
            for (Item item : found) {
                if (reader != current) {
                    return;
                }
                if (!item.kind.isSettings()) {
                    item.size = FileProgress.getSize(item.path);
                    SwingUtilities.invokeLater(() -> {
                        table.repaint();
                        showCount();
                    });
                }
            }
        }, "ATLauncher import");
        thread.setDaemon(true);
        reader = thread;
        thread.start();
    }

    private List<Item> getChosen() {
        return IntStream.of(table.getSelectedRows()).mapToObj(items::get).collect(Collectors.toList());
    }

    private void showCount() {
        List<Item> chosen = getChosen();
        long size = chosen.stream().mapToLong(item -> Math.max(0, item.size)).sum();
        importButton.setEnabled(!chosen.isEmpty());
        importButton.setText(size == 0 ? GetText.tr("Import")
            // #. {0} is a size, like "17.2 GB"
            : GetText.tr("Import {0}", FileProgress.formatSize(size)));
    }

    private void importChosen() {
        List<Item> chosen = getChosen();
        ProgressDialog<String> progress = new ProgressDialog<>(getTitle(), 0, GetText.tr("Copying"), this);
        progress.addThread(new Thread(() -> {
            try {
                progress.setReturnValue(ATLauncherImport.run(chosen).stream().map(ATLauncherImportDialog::getName)
                    .collect(Collectors.joining(", ")));
            } catch (InterruptedIOException e) {
                LogManager.info("The import from ATLauncher was cancelled");
            } catch (IOException e) {
                LogManager.logStackTrace("The import from ATLauncher failed", e, false);
                SwingUtilities.invokeLater(() -> DialogManager.okDialog().setParent(this).setTitle(getTitle())
                    .setContent(e.getMessage()).setType(DialogManager.ERROR).show());
            } finally {
                progress.close();
            }
        }));
        progress.start();

        if (chosen.stream().anyMatch(item -> item.kind.isSettings())) {
            showSettings();
        }
        String failed = progress.getReturnValue();
        if (failed == null) {
            // cancelled, or there was no space. Names can be taken now.
            table.repaint();
            return;
        }
        dispose();
        String text = failed.isEmpty() ? GetText.tr("Everything you chose was imported.")
            // #. {0} are names, of instances for example
            : GetText.tr("These couldn't be imported: {0}. The console says why.", failed);
        if (chosen.stream().anyMatch(item -> item.kind.isSettings())) {
            text += "\n\n" + GetText.tr("Some settings only change after a restart.");
        }
        DialogManager.okDialog().setParent(getOwner()).setTitle(getTitle()).setContent(text)
            .setType(failed.isEmpty() ? DialogManager.INFO : DialogManager.WARNING).show();
    }

    /**
     * Shows the new language, theme and values everywhere
     */
    private static void showSettings() {
        Language.setLanguage(App.settings.language);
        SettingsManager.post();
        App.loadTheme(App.settings.theme);
        FlatLaf.updateUILater();
        ThemeManager.post();
    }

    private static String getName(Item item) {
        switch (item.kind) {
            case LOOK:
                return GetText.tr("Settings: Launcher");
            case MODS:
                return GetText.tr("Settings: Mods");
            case GAME:
                return GetText.tr("Settings: Java and Minecraft");
            case NETWORK:
                return GetText.tr("Settings: Network");
            case COMMANDS:
                return GetText.tr("Settings: Commands");
            case BACKUPS:
                return GetText.tr("Backups");
            default:
                return item.name;
        }
    }

    private static String getDetails(Item item) {
        switch (item.kind) {
            case LOOK:
                return GetText.tr("Language, theme, windows, backups");
            case MODS:
                return GetText.tr("Where mods come from and what is checked");
            case GAME:
                return GetText.tr("Memory, Java, window size, variables");
            case NETWORK:
                return GetText.tr("Connections, proxy, Modrinth key");
            case COMMANDS:
                return GetText.tr("What runs before and after the game");
            case BACKUPS:
                return GetText.tr("Those that aren't here yet");
            default:
                String text = item.pack == null ? GetText.tr("Server")
                    : "Minecraft " + item.pack.minecraft
                        + (item.pack.loader == null ? "" : ", " + item.pack.getLoaderName());
                // #. {0} is something like "Minecraft 1.21.4, Fabric". The copy gets a number behind its name.
                return item.isHere() ? GetText.tr("{0} (name exists already)", text) : text;
        }
    }

    private class Items extends AbstractTableModel {
        private final String[] columns = { "", GetText.tr("Name"), GetText.tr("Details"), GetText.tr("Size") };

        @Override
        public int getRowCount() {
            return items.size();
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
            Item item = items.get(row);
            switch (column) {
                case CheckTable.CHECK_COLUMN:
                    return null; // the table knows
                case CheckTable.NAME_COLUMN:
                    return getName(item);
                case 2:
                    return getDetails(item);
                default:
                    return item.size < 0 ? "" : FileProgress.formatSize(item.size);
            }
        }
    }

    /**
     * Opens the window above the one that the component is in
     */
    public static void open(Component from) {
        new ATLauncherImportDialog(SwingUtilities.getWindowAncestor(from)).setVisible(true);
    }
}
