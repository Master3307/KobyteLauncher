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
import java.awt.KeyEventDispatcher;
import java.awt.KeyboardFocusManager;
import java.awt.Window;
import java.awt.event.KeyEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.io.IOException;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

import javax.annotation.Nullable;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.ListSelectionModel;
import javax.swing.UIManager;
import javax.swing.table.AbstractTableModel;
import javax.swing.table.DefaultTableCellRenderer;

import org.mini2Dx.gettext.GetText;

import com.atlauncher.App;
import com.atlauncher.check.Key;
import com.atlauncher.check.KeyBinds;
import com.atlauncher.check.KeyBinds.Bind;
import com.atlauncher.check.PackCheck;
import com.atlauncher.data.Instance;
import com.atlauncher.gui.components.PrimaryButton;
import com.atlauncher.managers.ActivityLog;
import com.atlauncher.managers.DialogManager;
import com.atlauncher.managers.LogManager;
import com.formdev.flatlaf.ui.FlatScrollPaneBorder;

/**
 * Changes the keys of an instance without starting the game. Shows first what has the same key as something else.
 */
public final class KeyBindsDialog extends JDialog {
    private static final int KEY_COLUMN = 2;

    private final Instance instance;
    private final KeyBinds keys;
    private final Model model = new Model();
    private final JTable table = new JTable(model);
    private final JCheckBox onlyClashes = new JCheckBox(GetText.tr("Only Keys That Are Used Twice"), true);
    private final JLabel status = new JLabel();
    private final JButton separate = new JButton(GetText.tr("Find Free Keys"));
    private final JButton remove = new JButton(GetText.tr("Remove Key"));
    private final KeyEventDispatcher listener = this::keyPressed;
    private Set<Bind> clashing = new HashSet<>();
    /**
     * What gets the next key that is pressed
     */
    @Nullable
    private Bind waiting;

    private KeyBindsDialog(Window parent, Instance instance, KeyBinds keys) {
        // #. {0} is the name of an instance
        super(parent, GetText.tr("Keys Of {0}", instance.getName()), ModalityType.DOCUMENT_MODAL);
        this.instance = instance;
        this.keys = keys;
        setDefaultCloseOperation(DISPOSE_ON_CLOSE);

        onlyClashes.addActionListener(e -> showKeys());
        separate.setToolTipText(GetText.tr("Gives mods with the same key another one. Minecraft's own keys stay."));
        separate.addActionListener(e -> {
            waiting = null;
            keys.separate();
            // what was changed should still be there to look at
            table.repaint();
            findClashes();
        });
        remove.addActionListener(e -> {
            Bind bind = getSelected();
            if (bind != null) {
                setKey(bind, Key.NONE);
            }
        });
        table.getSelectionModel().addListSelectionListener(e -> remove.setEnabled(getSelected() != null));
        remove.setEnabled(false);

        JPanel top = new JPanel(new BorderLayout());
        top.add(onlyClashes, BorderLayout.WEST);
        top.add(separate, BorderLayout.EAST);

        PrimaryButton save = new PrimaryButton(GetText.tr("Save"));
        save.addActionListener(e -> save());
        JButton cancel = new JButton(GetText.tr("Cancel"));
        cancel.addActionListener(e -> dispose());
        JPanel buttons = new JPanel();
        buttons.add(remove);
        buttons.add(save);
        buttons.add(cancel);
        JPanel bottom = new JPanel(new BorderLayout());
        bottom.add(status, BorderLayout.CENTER);
        bottom.add(buttons, BorderLayout.EAST);

        JPanel page = new JPanel(new BorderLayout(0, 10));
        page.setBorder(BorderFactory.createEmptyBorder(12, 12, 8, 12));
        page.add(top, BorderLayout.NORTH);
        page.add(createTable(), BorderLayout.CENTER);
        page.add(bottom, BorderLayout.SOUTH);
        setContentPane(page);

        findClashes();
        onlyClashes.setSelected(!clashing.isEmpty());
        showKeys();
        setSize(new Dimension(720, 520));
        setMinimumSize(new Dimension(560, 320));
        setLocationRelativeTo(parent);

        KeyboardFocusManager.getCurrentKeyboardFocusManager().addKeyEventDispatcher(listener);
    }

    public static void show(Window parent, Instance instance) {
        ProgressDialog<KeyBinds> progress = new ProgressDialog<>(GetText.tr("Reading The Keys"), false, parent);
        progress.addThread(new Thread(() -> {
            try {
                progress.setReturnValue(PackCheck.readKeys(instance));
            } catch (IOException e) {
                LogManager.logStackTrace("Couldn't read the keys", e);
            }
            progress.close();
        }));
        progress.start();

        KeyBinds keys = progress.getReturnValue();
        if (keys == null || keys.getBinds().isEmpty()) {
            DialogManager.okDialog().setParent(parent).setTitle(GetText.tr("Change Keys"))
                .setContent(GetText.tr("Start the game once, then its keys are here.")).setType(DialogManager.INFO)
                .show();
            return;
        }
        new KeyBindsDialog(parent, instance, keys).setVisible(true);
    }

    @Override
    public void dispose() {
        KeyboardFocusManager.getCurrentKeyboardFocusManager().removeKeyEventDispatcher(listener);
        super.dispose();
    }

    private JScrollPane createTable() {
        table.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        table.setRowHeight(28);
        table.setShowGrid(false);
        table.getTableHeader().setReorderingAllowed(false);
        table.getColumnModel().getColumn(0).setPreferredWidth(300);
        table.getColumnModel().getColumn(1).setPreferredWidth(180);
        table.getColumnModel().getColumn(KEY_COLUMN).setPreferredWidth(200);

        DefaultTableCellRenderer renderer = new DefaultTableCellRenderer() {
            @Override
            protected void setValue(Object value) {
                super.setValue(value);
                // names come from the mods
                putClientProperty("html.disable", true);
            }

            @Override
            public java.awt.Component getTableCellRendererComponent(JTable table, Object value, boolean isSelected,
                boolean hasFocus, int row, int column) {
                super.getTableCellRendererComponent(table, value, isSelected, false, row, column);
                boolean isBad = column == KEY_COLUMN && clashing.contains(model.shown.get(row));
                setForeground(isBad && !isSelected ? UIManager.getColor("CollapsiblePanel.error")
                    : isSelected ? table.getSelectionForeground() : table.getForeground());
                setFont(column == KEY_COLUMN ? App.THEME.getBoldFont() : table.getFont());
                return this;
            }
        };
        table.setDefaultRenderer(Object.class, renderer);

        table.addMouseListener(new MouseAdapter() {
            @Override
            public void mousePressed(MouseEvent e) {
                Bind clicked = table.columnAtPoint(e.getPoint()) == KEY_COLUMN ? getAt(table.rowAtPoint(e.getPoint()))
                    : null;
                if (waiting != null) {
                    // the buttons of the mouse can be keys too
                    setKey(waiting, Key.fromEvent(e));
                } else if (clicked != null && e.getButton() == MouseEvent.BUTTON1) {
                    waiting = clicked;
                    status.setText(GetText.tr("Press a key or a mouse button. Escape stops."));
                    table.repaint();
                }
            }
        });

        JScrollPane scroller = new JScrollPane(table);
        scroller.setBorder(new FlatScrollPaneBorder());
        return scroller;
    }

    private boolean keyPressed(KeyEvent e) {
        if (waiting == null || !isActive()) {
            return false;
        }
        if (e.getID() == KeyEvent.KEY_PRESSED) {
            String key = Key.fromEvent(e);
            if (e.getKeyCode() == KeyEvent.VK_ESCAPE) {
                waiting = null;
                findClashes();
            } else if (key != null) {
                setKey(waiting, key);
            }
            table.repaint();
        }
        // or a space would also press the button that has the focus
        e.consume();
        return true;
    }

    private void setKey(Bind bind, String key) {
        waiting = null;
        bind.setKey(key);
        findClashes();
        table.repaint();
    }

    @Nullable
    private Bind getSelected() {
        return getAt(table.getSelectedRow());
    }

    @Nullable
    private Bind getAt(int row) {
        return row < 0 || row >= model.shown.size() ? null : model.shown.get(row);
    }

    private void findClashes() {
        List<List<Bind>> clashes = keys.getClashes();
        clashing = clashes.stream().flatMap(List::stream).collect(Collectors.toSet());
        separate.setEnabled(!clashes.isEmpty());
        status.setText(clashes.isEmpty() ? GetText.tr("No key is used twice.")
            : GetText.tr("Click a key to change it."));
    }

    private void showKeys() {
        waiting = null;
        model.shown = new ArrayList<>();
        if (onlyClashes.isSelected()) {
            // the ones with the same key below each other
            keys.getClashes().forEach(model.shown::addAll);
        } else {
            model.shown.addAll(keys.getBinds());
        }
        model.fireTableDataChanged();
    }

    private void save() {
        if (App.launcher.minecraftLaunched) {
            DialogManager.okDialog().setParent(this).setTitle(GetText.tr("Change Keys"))
                .setContent(GetText.tr("Close Minecraft first, or it writes its own keys again when it ends."))
                .setType(DialogManager.ERROR).show();
            return;
        }

        try {
            keys.save();
            ActivityLog.PACK_CHECKS.write("Changed the keys of " + instance.getName());
            App.TOASTER.pop(GetText.tr("Keys saved"));
            dispose();
        } catch (IOException e) {
            LogManager.logStackTrace("Couldn't save the keys", e);
            App.TOASTER.popError(GetText.tr("Couldn't save the keys"));
        }
    }

    private final class Model extends AbstractTableModel {
        private List<Bind> shown = new ArrayList<>();

        @Override
        public int getRowCount() {
            return shown.size();
        }

        @Override
        public int getColumnCount() {
            return 3;
        }

        @Override
        public String getColumnName(int column) {
            return column == 0 ? GetText.tr("What It Does") : column == 1 ? GetText.tr("Mod") : GetText.tr("Key");
        }

        @Override
        public Object getValueAt(int row, int column) {
            Bind bind = shown.get(row);
            return column == 0 ? bind.getName() : column == 1 ? bind.getMod()
                : bind == waiting ? GetText.tr("Press a key…") : bind.describeKey();
        }
    }
}
