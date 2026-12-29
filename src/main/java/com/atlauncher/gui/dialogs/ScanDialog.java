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
import java.awt.Component;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Window;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import java.util.stream.Collectors;

import javax.swing.BorderFactory;
import javax.swing.ButtonGroup;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JRadioButton;
import javax.swing.JScrollPane;
import javax.swing.JTextField;
import javax.swing.JTextPane;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;

import org.mini2Dx.gettext.GetText;

import com.atlauncher.builders.HTMLBuilder;
import com.atlauncher.constants.UIConstants;
import com.atlauncher.data.ModManagement;
import com.atlauncher.managers.DialogManager;
import com.atlauncher.managers.InstanceManager;
import com.atlauncher.managers.ServerManager;
import com.atlauncher.security.FileScan;
import com.atlauncher.security.ModScanner;
import com.atlauncher.utils.FilePicker;
import com.google.common.html.HtmlEscapers;

/**
 * Asks what to scan for malware, much like the window for importing a pack: the library or a part of it, a link, or
 * files and folders. It stays open, so the next one can be scanned right after.
 */
public class ScanDialog extends JDialog {
    /**
     * More than these would only fill the screen. All of them are in the log.
     */
    private static final int MOST_NAMES = 10;

    private final JRadioButton useLibrary = new JRadioButton(GetText.tr("Library") + ":", true);
    private final JRadioButton useLink = new JRadioButton(GetText.tr("Link") + ":");
    private final JRadioButton useFiles = new JRadioButton(GetText.tr("Files") + ":");
    private final JComboBox<String> library = new JComboBox<>();
    private final JTextField link = new JTextField(30);
    private final JTextField files = new JTextField(17);
    private final JButton scan = new JButton(GetText.tr("Scan"));
    private final List<ModManagement> instancesAndServers = new ArrayList<>(InstanceManager.getInstances());
    private List<Path> chosen = new ArrayList<>();

    public ScanDialog(Window parent) {
        super(parent, GetText.tr("Scan Mods"), ModalityType.DOCUMENT_MODAL);
        setDefaultCloseOperation(DISPOSE_ON_CLOSE);
        instancesAndServers.addAll(ServerManager.getServers());

        JLabel info = new JLabel(new HTMLBuilder().center().text(GetText.tr(
            "Looks for viruses and suspicious code in mods, plugins and packs.<br/>Files from a link are only read, never started, and deleted afterwards."))
            .build());
        info.setHorizontalAlignment(JLabel.CENTER);
        info.setBorder(BorderFactory.createEmptyBorder(15, 15, 5, 15));

        library.addItem(GetText.tr("All instances and servers"));
        instancesAndServers.forEach(one -> library.addItem(one.getName()));
        library.addActionListener(e -> useLibrary.setSelected(true));
        if (instancesAndServers.isEmpty()) {
            useLibrary.setEnabled(false);
            library.setEnabled(false);
            useLink.setSelected(true);
        }

        link.putClientProperty("JTextField.placeholderText", "https://modrinth.com/mod/\u2026");
        link.getAccessibleContext().setAccessibleName(GetText.tr("Link"));
        link.addActionListener(e -> scan.doClick());
        link.getDocument().addDocumentListener(new DocumentListener() {
            @Override
            public void insertUpdate(DocumentEvent e) {
                useLink.setSelected(true);
                update();
            }

            @Override
            public void removeUpdate(DocumentEvent e) {
                update();
            }

            @Override
            public void changedUpdate(DocumentEvent e) {
                update();
            }
        });

        files.setEditable(false);
        files.getAccessibleContext().setAccessibleName(GetText.tr("Files"));
        JButton chooseFiles = new JButton(GetText.tr("Files"));
        chooseFiles.addActionListener(e -> choose(false));
        JButton chooseFolder = new JButton(GetText.tr("Folder"));
        chooseFolder.addActionListener(e -> choose(true));
        JPanel fileRow = new JPanel(new BorderLayout(5, 0));
        JPanel choosers = new JPanel(new FlowLayout(FlowLayout.TRAILING, 5, 0));
        choosers.add(chooseFiles);
        choosers.add(chooseFolder);
        fileRow.add(files, BorderLayout.CENTER);
        fileRow.add(choosers, BorderLayout.EAST);

        ButtonGroup group = new ButtonGroup();
        JPanel rows = new JPanel(new GridBagLayout());
        rows.setBorder(BorderFactory.createEmptyBorder(5, 15, 5, 15));
        addRow(rows, group, 0, useLibrary, library);
        addRow(rows, group, 1, useLink, link);
        addRow(rows, group, 2, useFiles, fileRow);

        scan.addActionListener(e -> scan());
        JButton close = new JButton(GetText.tr("Close"));
        close.addActionListener(e -> dispose());
        JPanel buttons = new JPanel();
        buttons.add(scan);
        buttons.add(close);

        add(info, BorderLayout.NORTH);
        add(rows, BorderLayout.CENTER);
        add(buttons, BorderLayout.SOUTH);
        getRootPane().setDefaultButton(scan);
        update();
        pack();
        setResizable(false);
        setLocationRelativeTo(parent);
    }

    private void addRow(JPanel rows, ButtonGroup group, int row, JRadioButton button, Component field) {
        group.add(button);
        button.addActionListener(e -> update());

        GridBagConstraints gbc = new GridBagConstraints();
        gbc.gridy = row;
        gbc.insets = UIConstants.LABEL_INSETS;
        gbc.anchor = GridBagConstraints.LINE_START;
        rows.add(button, gbc);
        gbc.insets = UIConstants.FIELD_INSETS;
        gbc.fill = GridBagConstraints.HORIZONTAL;
        gbc.weightx = 1;
        rows.add(field, gbc);
    }

    private void update() {
        scan.setEnabled(useLibrary.isSelected() || (useLink.isSelected() && !link.getText().trim().isEmpty())
            || (useFiles.isSelected() && !chosen.isEmpty()));
    }

    private void choose(boolean isFolder) {
        List<Path> found = FilePicker.open(this, isFolder);
        if (!found.isEmpty()) {
            chosen = found;
            files.setText(found.size() == 1 ? found.get(0).toString() : GetText.tr("{0} chosen", found.size()));
            useFiles.setSelected(true);
            update();
        }
    }

    private void scan() {
        if (useLibrary.isSelected()) {
            int index = library.getSelectedIndex();
            scanLibrary(index == 0 ? instancesAndServers
                : instancesAndServers.subList(index - 1, index));
        } else if (useLink.isSelected()) {
            scanFiles(fileScan -> fileScan.scanLink(link.getText()));
        } else {
            scanFiles(fileScan -> fileScan.scanFiles(chosen));
        }
    }

    private void scanLibrary(List<ModManagement> parts) {
        ProgressDialog<List<ModScanner.Result>> progress = new ProgressDialog<>(GetText.tr("Scan Mods"), parts.size(),
            GetText.tr("Scan Mods"), this);
        progress.addThread(new Thread(() -> {
            List<ModScanner.Result> results = new ArrayList<>();
            for (ModManagement instanceOrServer : parts) {
                if (progress.wasClosed) {
                    return;
                }
                progress.setLabel(GetText.tr("Scanning {0}", instanceOrServer.getName()));
                results.addAll(ModScanner.scan(instanceOrServer));
                progress.doneTask();
            }
            progress.setReturnValue(results);
            progress.close();
        }));
        progress.start();

        if (progress.getReturnValue() != null) {
            showResults(progress.getReturnValue(), new ArrayList<>(), new ArrayList<>(), true);
        }
    }

    private void scanFiles(Consumer<FileScan> start) {
        ProgressDialog<FileScan> progress = new ProgressDialog<>(GetText.tr("Scan Mods"), 0, GetText.tr("Scan Mods"),
            this);
        progress.setSize(420, 100);
        progress.setLocationRelativeTo(this);
        progress.addThread(new Thread(() -> {
            FileScan fileScan = new FileScan(progress::setLabel, () -> progress.wasClosed);
            start.accept(fileScan);
            progress.setReturnValue(fileScan);
            progress.close();
        }));
        progress.start();

        FileScan fileScan = progress.getReturnValue();
        if (fileScan != null && !progress.wasClosed) {
            showResults(fileScan.results, fileScan.strangers, fileScan.problems,
                fileScan.scanned > fileScan.strangers.size());
        }
    }

    /**
     * @param isScanned if there was anything that the scan understands, otherwise "nothing found" would be a lie
     */
    private void showResults(List<ModScanner.Result> results, List<String> strangers, List<String> problems,
        boolean isScanned) {
        List<ModScanner.Result> dangerous = results.stream().filter(ModScanner.Result::isDangerous)
            .collect(Collectors.toList());
        if (!dangerous.isEmpty()) {
            ModWarningDialog.show(this, dangerous, false);
            if (strangers.isEmpty() && problems.isEmpty()) {
                return;
            }
        }

        StringBuilder text = new StringBuilder();
        if (!strangers.isEmpty()) {
            text.append("<b>").append(GetText.tr("This has nothing to do with Minecraft:")).append("</b>")
                .append(list(strangers))
                .append(GetText.tr("The scan only knows mods, plugins and packs. Check these with an antivirus instead."))
                .append("<br/><br/>");
        }
        if (!problems.isEmpty()) {
            // alone it is the answer, and needs no heading
            if (isScanned || !strangers.isEmpty()) {
                text.append("<b>").append(GetText.tr("Good to know:")).append("</b>");
            }
            text.append(list(problems));
        }
        if (dangerous.isEmpty() && isScanned) {
            text.append(GetText.tr("Nothing dangerous found. No scan finds everything, so only use mods you trust."));
            if (!results.isEmpty()) {
                text.append("<br/><br/>")
                    .append(GetText.tr("These can do more than most mods, which is often fine:")).append("<br/><br/>")
                    .append(ModWarningDialog.describe(results));
            }
        }

        JTextPane pane = new JTextPane();
        pane.setContentType("text/html");
        pane.setEditable(false);
        pane.setText(new HTMLBuilder().text(text.toString()).build());
        pane.setSize(new Dimension(520, Short.MAX_VALUE));
        JScrollPane scrollPane = new JScrollPane(pane);
        scrollPane.setPreferredSize(new Dimension(550, Math.min(420, pane.getPreferredSize().height + 10)));
        pane.setCaretPosition(0);
        DialogManager.okDialog().setParent(this)
            .setTitle(isScanned || strangers.isEmpty() ? GetText.tr("Scan Mods") : GetText.tr("Not From Minecraft"))
            .setContent(scrollPane).setType(isScanned && problems.isEmpty() ? DialogManager.INFO : DialogManager.WARNING)
            .show();
    }

    private static String list(List<String> lines) {
        String shown = lines.stream().limit(MOST_NAMES)
            .map(line -> "<li>" + HtmlEscapers.htmlEscaper().escape(line) + "</li>").collect(Collectors.joining());
        return "<ul>" + shown + (lines.size() > MOST_NAMES
            ? "<li>" + GetText.tr("And {0} more, see the scanner's log", lines.size() - MOST_NAMES) + "</li>" : "")
            + "</ul>";
    }
}
