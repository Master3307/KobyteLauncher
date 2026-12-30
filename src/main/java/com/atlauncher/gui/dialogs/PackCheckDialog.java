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
import java.awt.FlowLayout;
import java.awt.GridBagLayout;
import java.awt.Window;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

import javax.swing.BorderFactory;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.UIManager;

import org.mini2Dx.gettext.GetText;

import com.atlauncher.App;
import com.atlauncher.check.Finding;
import com.atlauncher.check.PackCheck;
import com.atlauncher.data.Instance;
import com.atlauncher.data.ModManagement;
import com.atlauncher.gui.SideWindows;
import com.atlauncher.gui.components.LineIcon;
import com.atlauncher.gui.components.Page;
import com.atlauncher.gui.components.PrimaryButton;
import com.atlauncher.gui.components.SectionHeader;
import com.atlauncher.gui.components.TextLines;
import com.atlauncher.managers.DialogManager;
import com.atlauncher.managers.InstanceManager;
import com.atlauncher.managers.ServerManager;
import com.atlauncher.utils.Utils;

/**
 * Shows what is wrong with a pack, with a button for each fix and one for all of them
 */
public final class PackCheckDialog extends JDialog {
    /**
     * A mod that was added can need another one, which is only found after that
     */
    private static final int MAX_ROUNDS = 6;
    private static final int LINE_LENGTH = 95;

    private final JComboBox<ModManagement> packs = new JComboBox<>();
    private final JPanel list = new JPanel(new BorderLayout());
    private final PrimaryButton fixAll = new PrimaryButton(GetText.tr("Fix All"));
    private final JButton changeKeys = new JButton(GetText.tr("Change Keys"));
    private List<Finding> findings = Collections.emptyList();

    private PackCheckDialog(Window parent, ModManagement pack) {
        super(parent, GetText.tr("Pack Check"), ModalityType.DOCUMENT_MODAL);
        setDefaultCloseOperation(DISPOSE_ON_CLOSE);

        InstanceManager.getInstances().forEach(packs::addItem);
        ServerManager.getServers().forEach(packs::addItem);
        packs.setSelectedItem(pack);
        if (packs.getSelectedItem() != pack) {
            // one of ATLauncher's, which isn't in our list
            packs.insertItemAt(pack, 0);
            packs.setSelectedIndex(0);
        }
        packs.setRenderer(new javax.swing.DefaultListCellRenderer() {
            @Override
            public java.awt.Component getListCellRendererComponent(javax.swing.JList<?> list, Object value, int index,
                boolean isSelected, boolean hasFocus) {
                String name = value == null ? "" : value instanceof Instance ? ((ModManagement) value).getName()
                    // #. {0} is the name of a server
                    : GetText.tr("{0} (Server)", ((ModManagement) value).getName());
                return super.getListCellRendererComponent(list, name, index, isSelected, hasFocus);
            }
        });
        packs.addActionListener(e -> check());

        fixAll.addActionListener(e -> fixAll());
        JButton again = new JButton(GetText.tr("Check Again"));
        again.addActionListener(e -> check());
        changeKeys.addActionListener(e -> KeyBindsDialog.show(this, (Instance) getPack()));
        JButton close = new JButton(GetText.tr("Close"));
        close.addActionListener(e -> dispose());
        JPanel buttons = new JPanel();
        for (JButton button : new JButton[] { fixAll, again, changeKeys, close }) {
            buttons.add(button);
        }

        JPanel page = new JPanel(new BorderLayout(0, 8));
        page.setBorder(BorderFactory.createEmptyBorder(12, 0, 8, 0));
        JPanel top = new JPanel(new BorderLayout());
        top.setBorder(BorderFactory.createEmptyBorder(0, 12, 0, 12));
        top.add(packs, BorderLayout.CENTER);
        page.add(top, BorderLayout.NORTH);
        page.add(Utils.wrapInVerticalScroller(list, 16), BorderLayout.CENTER);
        page.add(buttons, BorderLayout.SOUTH);
        setContentPane(page);

        setSize(new Dimension(760, 560));
        setMinimumSize(new Dimension(600, 360));
        setLocationRelativeTo(parent);
    }

    /**
     * Checks first and opens the window then, so there is only one thing to look at
     */
    public static void show(Window parent, ModManagement pack) {
        SideWindows.closeAll("check");
        PackCheckDialog dialog = new PackCheckDialog(parent, pack);
        List<Finding> found = find(parent, pack);
        if (found != null) {
            dialog.setFindings(found);
            SideWindows.open("check", null, () -> dialog, () -> {
            });
        }
    }

    /**
     * After a crash. Asks, because the user may only have closed the game in an unusual way.
     *
     * @return if the user wants it. The window opens a little later then.
     */
    public static boolean offer(ModManagement pack) {
        Window parent = App.launcher.getParent();
        // #. {0} is the name of an instance
        int answer = DialogManager.optionDialog().setParent(parent).setTitle(GetText.tr("{0} Crashed", pack.getName()))
            .setContent(GetText.tr("The launcher can look for the reason and often fix it."))
            .addOption(GetText.tr("Check Pack"), true).addOption(GetText.tr("Close")).setType(DialogManager.ERROR)
            .show();
        if (answer != 0) {
            return false;
        }
        javax.swing.SwingUtilities.invokeLater(() -> show(parent, pack));
        return true;
    }

    private ModManagement getPack() {
        return (ModManagement) packs.getSelectedItem();
    }

    /**
     * @return null if the user closed it
     */
    private static List<Finding> find(Window parent, ModManagement pack) {
        ProgressDialog<List<Finding>> progress = new ProgressDialog<>(GetText.tr("Checking {0}", pack.getName()), 0,
            GetText.tr("Checking {0}", pack.getName()), parent);
        progress.addThread(new Thread(() -> {
            progress.setReturnValue(PackCheck.find(pack, true));
            progress.close();
        }));
        progress.start();
        return progress.getReturnValue();
    }

    private void check() {
        List<Finding> found = find(this, getPack());
        if (found != null) {
            setFindings(found);
        }
    }

    private void setFindings(List<Finding> found) {
        findings = found;
        fixAll.setVisible(!getSureActions(new HashSet<>()).isEmpty());
        changeKeys.setVisible(getPack() instanceof Instance);

        JPanel rows = new JPanel();
        rows.setLayout(new BoxLayout(rows, BoxLayout.PAGE_AXIS));
        addRows(rows, Finding.Kind.PROBLEM, GetText.tr("Problems"));
        addRows(rows, Finding.Kind.HINT, GetText.tr("Could Be Better"));

        list.removeAll();
        list.add(found.isEmpty() ? createAllGood() : Page.atTop(rows), BorderLayout.CENTER);
        list.revalidate();
        list.repaint();
    }

    private static JPanel createAllGood() {
        JLabel text = new JLabel(GetText.tr("Nothing wrong was found."), LineIcon.CHECK.at(28), JLabel.CENTER);
        text.setIconTextGap(12);
        text.setFont(App.THEME.getBoldFont().deriveFont(16f));
        JPanel middle = new JPanel(new GridBagLayout());
        middle.add(text);
        return middle;
    }

    private void addRows(JPanel rows, Finding.Kind kind, String title) {
        List<Finding> some = findings.stream().filter(finding -> finding.kind == kind).collect(Collectors.toList());
        if (!some.isEmpty()) {
            rows.add(new SectionHeader(title));
            some.forEach(finding -> rows.add(createRow(finding)));
        }
    }

    private JPanel createRow(Finding finding) {
        JLabel icon = new JLabel(LineIcon.WARNING.at(20));
        icon.setForeground(new java.awt.Color(UIManager.getColor(finding.kind == Finding.Kind.PROBLEM
            ? "CollapsiblePanel.error" : "Label.disabledForeground").getRGB()));
        icon.setVerticalAlignment(JLabel.TOP);

        JLabel title = new JLabel(finding.title);
        title.setFont(App.THEME.getBoldFont().deriveFont(14f));
        title.putClientProperty("html.disable", true);
        TextLines text = new TextLines();
        text.setText(finding.text, LINE_LENGTH);

        JPanel buttons = new JPanel(new FlowLayout(FlowLayout.LEADING, 6, 0));
        // this layout also puts its gap in front of the first button
        buttons.setBorder(BorderFactory.createEmptyBorder(6, -6, 0, 0));
        for (Finding.Action action : finding.actions) {
            JButton button = new JButton(action.name);
            button.putClientProperty("html.disable", true);
            button.addActionListener(e -> run(action));
            buttons.add(button);
        }

        JPanel texts = new JPanel(new BorderLayout(0, 2));
        texts.add(title, BorderLayout.NORTH);
        texts.add(text, BorderLayout.CENTER);
        if (!finding.actions.isEmpty()) {
            texts.add(buttons, BorderLayout.SOUTH);
        }

        JPanel row = new JPanel(new BorderLayout(12, 0));
        row.setBorder(BorderFactory.createEmptyBorder(8, 5, 12, 5));
        row.add(icon, BorderLayout.WEST);
        row.add(texts, BorderLayout.CENTER);
        return row;
    }

    private void run(Finding.Action action) {
        if (action.window != null) {
            action.window.accept(this);
            return;
        }
        fix(Collections.singletonList(action), 1);
    }

    private void fixAll() {
        fix(getSureActions(new HashSet<>()), MAX_ROUNDS);
    }

    private List<Finding.Action> getSureActions(Set<String> tried) {
        return getSureActions(findings, tried);
    }

    /**
     * @param tried what was done already and wouldn't work a second time
     */
    private static List<Finding.Action> getSureActions(List<Finding> findings, Set<String> tried) {
        return findings.stream().filter(finding -> finding.getSureAction() != null && tried.add(finding.toString()))
            .map(Finding::getSureAction).collect(Collectors.toList());
    }

    /**
     * @param rounds how often to look for what is left afterwards and fix that too
     */
    private void fix(Collection<Finding.Action> actions, int rounds) {
        if (App.launcher.minecraftLaunched) {
            DialogManager.okDialog().setParent(this).setTitle(GetText.tr("Pack Check"))
                .setContent(GetText.tr("Close Minecraft first.")).setType(DialogManager.ERROR).show();
            return;
        }

        ModManagement pack = getPack();
        List<String> failed = new ArrayList<>();
        ProgressDialog<Void> progress = new ProgressDialog<>(GetText.tr("Fixing {0}", pack.getName()), 0,
            GetText.tr("Fixing {0}", pack.getName()), this);
        List<Finding> left = new ArrayList<>();
        progress.addThread(new Thread(() -> {
            Set<String> tried = new HashSet<>();
            findings.stream().filter(finding -> actions.contains(finding.getSureAction()))
                .forEach(finding -> tried.add(finding.toString()));
            Collection<Finding.Action> next = actions;
            for (int round = 0; round < rounds && !next.isEmpty() && !progress.wasClosed; round++) {
                failed.addAll(PackCheck.run(pack, next, progress));
                next = rounds == 1 ? Collections.emptyList() : getSureActions(PackCheck.find(pack, false), tried);
            }
            left.addAll(PackCheck.find(pack, true));
            progress.close();
        }));
        progress.start();

        if (progress.wasClosed) {
            check();
        } else {
            setFindings(left);
        }
        if (failed.isEmpty()) {
            App.TOASTER.pop(GetText.tr("Fixed"));
        } else {
            App.TOASTER.popError(failed.stream().distinct().limit(3).collect(Collectors.joining(" ")));
        }
    }
}
