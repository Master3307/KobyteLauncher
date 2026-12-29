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
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

import javax.swing.BorderFactory;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.UIManager;

import org.mini2Dx.gettext.GetText;

import com.atlauncher.App;
import com.atlauncher.builders.HTMLBuilder;
import com.atlauncher.compat.ModUpdates;
import com.atlauncher.compat.UpdateSolver;
import com.atlauncher.data.DisableableMod;
import com.atlauncher.data.ModManagement;
import com.atlauncher.gui.components.ModRow;
import com.atlauncher.gui.components.SectionHeader;
import com.atlauncher.managers.DialogManager;
import com.atlauncher.utils.Utils;
import com.google.common.html.HtmlEscapers;

/**
 * Shows the mod updates that work together, for one instance or for many. All of them are selected, so one click
 * installs them. Says right away if a different selection would not work.
 */
public class ModUpdatesDialog extends JDialog {
    /**
     * What can be ticked, by the instance or server it belongs to
     */
    private final Map<ModUpdates, Map<ModUpdates.Update, JCheckBox>> boxes = new LinkedHashMap<>();
    private final JLabel warning = new JLabel();
    private final JButton updateButton = new JButton();

    private ModUpdatesDialog(Window parent, List<ModUpdates> found) {
        super(parent, GetText.tr("Mod Updates"), ModalityType.DOCUMENT_MODAL);
        setDefaultCloseOperation(DISPOSE_ON_CLOSE);
        setLayout(new BorderLayout());

        JPanel list = new JPanel();
        list.setLayout(new BoxLayout(list, BoxLayout.PAGE_AXIS));
        list.setBorder(BorderFactory.createEmptyBorder(0, 10, 10, 10));
        found.forEach(updates -> addUpdates(list, updates));

        // keeps the rows at the top instead of spreading them over the window
        JPanel page = new JPanel(new BorderLayout());
        page.add(list, BorderLayout.NORTH);
        add(Utils.wrapInVerticalScroller(page, 16), BorderLayout.CENTER);

        warning.setForeground(UIManager.getColor("CollapsiblePanel.error"));
        warning.setBorder(BorderFactory.createEmptyBorder(5, 0, 5, 0));
        JPanel buttons = new JPanel();
        updateButton.addActionListener(e -> update());
        JButton cancelButton = new JButton(GetText.tr("Cancel"));
        cancelButton.addActionListener(e -> dispose());
        buttons.add(updateButton);
        buttons.add(cancelButton);

        JPanel bottom = new JPanel(new BorderLayout());
        bottom.setBorder(BorderFactory.createEmptyBorder(0, 10, 5, 10));
        bottom.add(warning, BorderLayout.CENTER);
        bottom.add(buttons, BorderLayout.SOUTH);
        add(bottom, BorderLayout.SOUTH);

        selectionChanged();
        setSize(new Dimension(650, 500));
        setMinimumSize(new Dimension(500, 300));
        setLocationRelativeTo(parent);
    }

    /**
     * Looks for updates and shows them.
     *
     * @param mods the mods to look at, by the instance or server they belong to
     */
    public static void check(Window parent, Map<ModManagement, List<DisableableMod>> mods) {
        ProgressDialog<List<ModUpdates>> progress = new ProgressDialog<>(GetText.tr("Checking For Updates"),
            mods.size(), GetText.tr("Checking For Updates"), parent);
        progress.addThread(new Thread(() -> {
            List<ModUpdates> found = new ArrayList<>();
            for (Map.Entry<ModManagement, List<DisableableMod>> entry : mods.entrySet()) {
                if (progress.wasClosed) {
                    return;
                }
                ModUpdates updates = ModUpdates.find(entry.getKey(), entry.getValue());
                if (!updates.getUpdates().isEmpty()) {
                    found.add(updates);
                }
                progress.doneTask();
            }
            progress.setReturnValue(found);
            progress.close();
        }));
        progress.start();

        List<ModUpdates> found = progress.getReturnValue();
        if (found == null) {
            return;
        }

        if (found.isEmpty()) {
            DialogManager.okDialog().setParent(parent).setTitle(GetText.tr("Mod Updates"))
                .setContent(GetText.tr("All mods are up to date.")).setType(DialogManager.INFO).show();
        } else {
            new ModUpdatesDialog(parent, found).setVisible(true);
        }
    }

    private void addUpdates(JPanel list, ModUpdates updates) {
        Map<ModUpdates.Update, JCheckBox> own = new LinkedHashMap<>();
        boxes.put(updates, own);
        list.add(new SectionHeader(updates.instanceOrServer.getName()));

        for (ModUpdates.Update update : updates.getUpdates()) {
            ModRow row;
            if (update.getVersion() == null) {
                row = new ModRow(update.name).versions(null, update.installedVersion);
                // #. Behind a mod that can't be updated yet
                row.hint(GetText.tr("stays as it is"));
            } else {
                JCheckBox box = new JCheckBox(update.name, true);
                box.addActionListener(e -> selectionChanged());
                own.put(update, box);
                row = new ModRow(box).versions(update.installedVersion, update.getVersion().versionNumber);
                if (update.installedVersion == null) {
                    // #. Behind a mod that isn't installed yet
                    row.hint(GetText.tr("new, another mod needs it"));
                }
            }

            if (update.heldBackBy != null) {
                // #. {0} is a version, {1} is why it can't be used, like "Iris needs Sodium 0.6.x"
                row.reason(GetText.tr("{0} is out, but {1}.", update.getNewest().versionNumber,
                    ModUpdates.describe(update.heldBackBy)), update.getVersion() == null ? 0 : 24);
            }
            list.add(row);
        }
    }

    /**
     * Names of mods come from other people, so they must not be read as HTML
     */
    private static String html(String text) {
        return new HTMLBuilder().split(90).text(HtmlEscapers.htmlEscaper().escape(text)).build();
    }

    private Set<UpdateSolver.Row> getSelected(ModUpdates updates) {
        return boxes.get(updates).entrySet().stream().filter(entry -> entry.getValue().isSelected())
            .map(Map.Entry::getKey).collect(Collectors.toSet());
    }

    private void selectionChanged() {
        Set<String> problems = new HashSet<>();
        int count = 0;
        for (ModUpdates updates : boxes.keySet()) {
            Set<UpdateSolver.Row> selected = getSelected(updates);
            count += selected.size();
            updates.getProblems(selected).forEach(problem -> problems.add(ModUpdates.describe(problem)));
        }

        warning.setVisible(!problems.isEmpty());
        warning.setText(html(GetText.tr("This selection won't work: {0}.", String.join("; ", problems))));
        updateButton.setEnabled(count > 0);
        updateButton.setText(problems.isEmpty() ? GetText.tr("Update ({0})", count) : GetText.tr("Update Anyway"));
    }

    private void update() {
        int count = boxes.keySet().stream().mapToInt(updates -> getSelected(updates).size()).sum();
        ProgressDialog<Void> progress = new ProgressDialog<>(GetText.tr("Updating Mods"), count,
            GetText.tr("Updating Mods"), this);
        progress.addThread(new Thread(() -> {
            for (ModUpdates updates : boxes.keySet()) {
                Set<UpdateSolver.Row> selected = getSelected(updates);
                updates.install(updates.getUpdates().stream().filter(selected::contains).collect(Collectors.toList()),
                    progress);
            }
            progress.close();
        }));
        progress.start();
        dispose();
        App.TOASTER.pop(GetText.tr("Mods updated"));
    }
}
