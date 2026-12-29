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
package com.atlauncher.gui.components;

import java.awt.AWTEvent;
import java.awt.Component;
import java.awt.EventQueue;
import java.awt.event.KeyEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;

import javax.swing.DefaultListSelectionModel;
import javax.swing.JCheckBox;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JTable;
import javax.swing.KeyStroke;
import javax.swing.SwingConstants;
import javax.swing.UIManager;
import javax.swing.table.TableCellRenderer;
import javax.swing.table.TableModel;

import com.formdev.flatlaf.ui.FlatLineBorder;

/**
 * A table that works like a list of check boxes: whatever is done to one row, the others stay chosen. Dragging and Shift
 * do to the rows in between what was done to the first one. The model's first column has to be of the type Boolean, and
 * shows the boxes.
 */
public class CheckTable extends JTable {
    public static final int CHECK_COLUMN = 0;
    /**
     * Has the name of what is chosen, and shows where the keyboard is
     */
    public static final int NAME_COLUMN = 1;

    private boolean isChoosing = false;
    /**
     * Only then the table shows where the keyboard is
     */
    private boolean isKeyboardUsed = false;

    public CheckTable(TableModel model) {
        super(model);
        setFillsViewportHeight(true);
        setShowGrid(false);
        getTableHeader().setReorderingAllowed(false);
        ((JLabel) getTableHeader().getDefaultRenderer()).setHorizontalAlignment(SwingConstants.LEADING);
        getColumnModel().getColumn(CHECK_COLUMN).setMaxWidth(36);
        getColumnModel().getColumn(CHECK_COLUMN).setHeaderRenderer(new CheckAllRenderer());
        getTableHeader().addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
                if (columnAtPoint(e.getPoint()) == CHECK_COLUMN) {
                    if (areAllChosen()) {
                        clearSelection();
                    } else {
                        selectAll();
                    }
                }
            }
        });
        getSelectionModel().addListSelectionListener(e -> getTableHeader().repaint());
        // Swing's own name for choosing one more or one less
        getInputMap(JComponent.WHEN_ANCESTOR_OF_FOCUSED_COMPONENT).put(KeyStroke.getKeyStroke(KeyEvent.VK_SPACE, 0),
            "toggleAndAnchor");
    }

    /**
     * @param column in the model
     * @return false if a click there does something else
     */
    protected boolean isForChoosing(int column) {
        return true;
    }

    private boolean areAllChosen() {
        return getRowCount() > 0 && getSelectedRowCount() == getRowCount();
    }

    @Override
    public Object getValueAt(int row, int column) {
        return convertColumnIndexToModel(column) == CHECK_COLUMN ? isRowSelected(row) : super.getValueAt(row, column);
    }

    @Override
    public void changeSelection(int row, int column, boolean toggle, boolean extend) {
        AWTEvent event = EventQueue.getCurrentEvent();
        isKeyboardUsed = !(event instanceof MouseEvent);
        if (!isKeyboardUsed) {
            if (event.getID() == MouseEvent.MOUSE_PRESSED) {
                isChoosing = isForChoosing(convertColumnIndexToModel(column));
            }
            if (isChoosing) {
                super.changeSelection(row, column, true, extend);
            }
        } else if (toggle) {
            super.changeSelection(row, column, true, extend);
        } else {
            // the arrow keys only walk through the list, the space bar chooses
            DefaultListSelectionModel rows = (DefaultListSelectionModel) getSelectionModel();
            if (extend && rows.getAnchorSelectionIndex() >= 0) {
                rows.addSelectionInterval(rows.getAnchorSelectionIndex(), row);
            } else {
                rows.setAnchorSelectionIndex(row);
                rows.moveLeadSelectionIndex(row);
            }
            scrollRectToVisible(getCellRect(row, column, true));
            repaint();
        }
    }

    @Override
    public Component prepareRenderer(TableCellRenderer renderer, int row, int column) {
        Component cell = super.prepareRenderer(renderer, row, column);
        if (isKeyboardUsed && isFocusOwner() && convertColumnIndexToModel(column) == NAME_COLUMN
            && row == getSelectionModel().getLeadSelectionIndex() && cell instanceof JComponent) {
            // FlatLaf's own border is only visible in tables that can be edited
            ((JComponent) cell).setBorder(new FlatLineBorder(UIManager.getInsets("Table.cellMargins"),
                UIManager.getColor("Component.focusedBorderColor")));
        }
        return cell;
    }

    /**
     * The box in the header, which chooses all rows that are shown
     */
    private class CheckAllRenderer implements TableCellRenderer {
        private final JCheckBox box = new JCheckBox();

        @Override
        public Component getTableCellRendererComponent(JTable table, Object value, boolean isSelected,
            boolean hasFocus, int row, int column) {
            box.updateUI();
            box.setHorizontalAlignment(SwingConstants.CENTER);
            box.setBackground(table.getTableHeader().getBackground());
            box.setSelected(areAllChosen());
            return box;
        }
    }
}
