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
package com.atlauncher.gui;

import java.awt.Component;
import java.awt.Window;
import java.awt.datatransfer.DataFlavor;
import java.awt.datatransfer.UnsupportedFlavorException;
import java.io.File;
import java.io.IOException;
import java.nio.file.Path;
import java.util.List;
import java.util.function.BooleanSupplier;
import java.util.stream.Collectors;

import javax.swing.JComponent;
import javax.swing.JMenuItem;
import javax.swing.JPopupMenu;
import javax.swing.SwingUtilities;
import javax.swing.TransferHandler;

import org.mini2Dx.gettext.GetText;

import com.atlauncher.App;
import com.atlauncher.constants.UIConstants;
import com.atlauncher.gui.dialogs.OtherLaunchersDialog;
import com.atlauncher.gui.dialogs.ProgressDialog;
import com.atlauncher.managers.AccountManager;
import com.atlauncher.managers.DialogManager;
import com.atlauncher.packs.FoundPack;
import com.atlauncher.utils.FilePicker;
import com.atlauncher.utils.ImportPackUtils;

/**
 * Imports packs that the user chose, dropped or gave a link to. Every way ends in the window that installs an instance.
 */
public final class PackImporter {
    private PackImporter() {}

    public static boolean importLink(Component from, String link) {
        return run(from, () -> ImportPackUtils.loadFromUrl(link));
    }

    /**
     * One after the other, because each has its own window with a name to choose
     */
    public static void importFiles(Component from, List<Path> files) {
        for (Path file : files) {
            if (!run(from, () -> ImportPackUtils.loadFromFile(file.toFile()))) {
                return;
            }
        }
    }

    public static void importFound(Component from, List<FoundPack> packs) {
        for (FoundPack pack : packs) {
            if (!run(from, () -> ImportPackUtils.loadFromFolder(pack.folder, true))) {
                return;
            }
        }
    }

    /**
     * The same choices as on the Add Pack page, for a button on another one
     */
    public static JPopupMenu createMenu(JComponent from) {
        JPopupMenu menu = new JPopupMenu();
        addItem(menu, GetText.tr("Files"),
            () -> importFiles(from, FilePicker.open(SwingUtilities.getWindowAncestor(from), false)));
        addItem(menu, GetText.tr("Folder"),
            () -> importFiles(from, FilePicker.open(SwingUtilities.getWindowAncestor(from), true)));
        addItem(menu, GetText.tr("Link"), () -> {
            String link = DialogManager.okDialog().setTitle(GetText.tr("Import Pack"))
                .setContent(GetText.tr("Link to a pack:")).showInput();
            if (link != null && !link.trim().isEmpty()) {
                importLink(from, link.trim());
            }
        });
        addItem(menu, GetText.tr("Another Launcher"), () -> OtherLaunchersDialog.show(from));
        return menu;
    }

    private static void addItem(JPopupMenu menu, String text, Runnable onClick) {
        JMenuItem item = new JMenuItem(text);
        item.addActionListener(e -> onClick.run());
        menu.add(item);
    }

    private static boolean run(Component from, BooleanSupplier task) {
        Window window = SwingUtilities.getWindowAncestor(from);
        if (AccountManager.getSelectedAccount() == null) {
            DialogManager.okDialog().setParent(window).setTitle(GetText.tr("No Account Selected"))
                .setContent(GetText.tr("Cannot create instance as you have no account selected."))
                .setType(DialogManager.ERROR).show();

            if (AccountManager.getAccounts().isEmpty()) {
                App.navigate(UIConstants.LAUNCHER_ACCOUNTS_TAB);
            }
            return false;
        }

        ProgressDialog<Boolean> dialog = new ProgressDialog<>(GetText.tr("Import Pack"), 0,
            GetText.tr("Reading the pack"), window);
        dialog.addThread(new Thread(() -> {
            try {
                dialog.setReturnValue(task.getAsBoolean());
            } finally {
                dialog.close();
            }
        }));
        dialog.start();

        if (Boolean.TRUE.equals(dialog.getReturnValue())) {
            return true;
        }
        if (!dialog.wasClosed) {
            DialogManager.okDialog().setParent(window).setTitle(GetText.tr("Not Imported"))
                .setContent(GetText.tr("This isn't a pack we can read, or it doesn't say which Minecraft it needs. The console says more."))
                .setType(DialogManager.ERROR).show();
        }
        return false;
    }

    /**
     * For pages where files, folders and links can be dropped anywhere
     */
    public static TransferHandler createDropHandler() {
        return new TransferHandler() {
            @Override
            public boolean canImport(TransferSupport support) {
                return support.isDataFlavorSupported(DataFlavor.javaFileListFlavor)
                    || support.isDataFlavorSupported(DataFlavor.stringFlavor);
            }

            @Override
            public boolean importData(TransferSupport support) {
                Component target = support.getComponent();
                try {
                    if (support.isDataFlavorSupported(DataFlavor.javaFileListFlavor)) {
                        List<File> files = (List<File>) support.getTransferable()
                            .getTransferData(DataFlavor.javaFileListFlavor);
                        List<Path> paths = files.stream().map(File::toPath)
                            .collect(Collectors.toList());
                        // the other program waits until this method is done
                        SwingUtilities.invokeLater(() -> importFiles(target, paths));
                    } else {
                        String link = ((String) support.getTransferable().getTransferData(DataFlavor.stringFlavor))
                            .trim();
                        if (!link.startsWith("https://")) {
                            return false;
                        }
                        SwingUtilities.invokeLater(() -> importLink(target, link));
                    }
                    return true;
                } catch (IOException | UnsupportedFlavorException e) {
                    return false;
                }
            }
        };
    }
}
