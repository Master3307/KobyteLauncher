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
package com.atlauncher.gui.dialogs;

import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Window;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import javax.swing.BorderFactory;
import javax.swing.DefaultListModel;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JDialog;
import javax.swing.JList;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.SwingUtilities;

import org.mini2Dx.gettext.GetText;

import com.atlauncher.gui.PackImporter;
import com.atlauncher.gui.components.PrimaryButton;
import com.atlauncher.managers.DialogManager;
import com.atlauncher.packs.FoundPack;
import com.atlauncher.packs.OtherLaunchers;

/**
 * The instances of other launchers on this computer, to import one or more of them. The originals stay as they are.
 */
public class OtherLaunchersDialog extends JDialog {
    private final DefaultListModel<Entry> entries = new DefaultListModel<>();

    private static class Entry {
        final FoundPack pack;
        final String text;

        Entry(FoundPack pack, String launcher) {
            this.pack = pack;
            this.text = "<html><b>" + pack.name.replace("&", "&amp;").replace("<", "&lt;") + "</b>&nbsp; "
                + pack.getVersions() + "&nbsp; " + launcher + "</html>";
        }

        @Override
        public String toString() {
            return text;
        }
    }

    private OtherLaunchersDialog(Component from, Window parent, Map<String, List<FoundPack>> found) {
        super(parent, GetText.tr("From Another Launcher"), ModalityType.DOCUMENT_MODAL);
        setDefaultCloseOperation(DISPOSE_ON_CLOSE);

        found.forEach((launcher, packs) -> packs.forEach(pack -> entries.addElement(new Entry(pack, launcher))));
        JList<Entry> list = new JList<>(entries);
        list.setName("foundPacks");
        list.setFixedCellHeight(30);

        JButton importButton = new PrimaryButton(GetText.tr("Import"));
        importButton.setEnabled(false);
        list.addListSelectionListener(e -> importButton.setEnabled(!list.isSelectionEmpty()));
        importButton.addActionListener(e -> {
            List<FoundPack> chosen = list.getSelectedValuesList().stream().map(entry -> entry.pack)
                .collect(Collectors.toList());
            dispose();
            PackImporter.importFound(from, chosen);
        });
        JButton cancelButton = new JButton(GetText.tr("Cancel"));
        cancelButton.addActionListener(e -> dispose());

        JPanel buttons = new JPanel(new FlowLayout(FlowLayout.TRAILING));
        buttons.add(cancelButton);
        buttons.add(importButton);

        JPanel content = new JPanel(new BorderLayout(0, 8));
        content.setBorder(BorderFactory.createEmptyBorder(12, 12, 8, 12));
        content.add(new JScrollPane(list), BorderLayout.CENTER);
        content.add(buttons, BorderLayout.SOUTH);
        setContentPane(content);
        getRootPane().setDefaultButton(importButton);
        setSize(new Dimension(640, 460));
        setLocationRelativeTo(parent);
    }

    /**
     * Looks for them first, which can take a moment on a slow disk
     */
    public static void show(JComponent from) {
        Window parent = SwingUtilities.getWindowAncestor(from);
        ProgressDialog<Map<String, List<FoundPack>>> progress = new ProgressDialog<>(
            GetText.tr("From Another Launcher"), 0, GetText.tr("Looking for instances"), parent);
        progress.addThread(new Thread(() -> {
            try {
                progress.setReturnValue(OtherLaunchers.find());
            } finally {
                progress.close();
            }
        }));
        progress.start();

        Map<String, List<FoundPack>> found = progress.getReturnValue();
        if (found == null) {
            return;
        }
        if (found.isEmpty()) {
            DialogManager.okDialog().setParent(parent).setTitle(GetText.tr("From Another Launcher"))
                .setContent(GetText.tr("No other launcher with instances was found. You can still choose a folder."))
                .setType(DialogManager.INFO).show();
            return;
        }
        new OtherLaunchersDialog(from, parent, found).setVisible(true);
    }
}
