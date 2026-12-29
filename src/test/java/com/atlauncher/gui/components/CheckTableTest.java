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

import static org.junit.jupiter.api.Assertions.assertArrayEquals;

import java.awt.Point;
import java.awt.Rectangle;
import java.awt.Toolkit;
import java.awt.event.InputEvent;
import java.awt.event.MouseEvent;
import java.util.concurrent.atomic.AtomicReference;

import javax.swing.SwingUtilities;
import javax.swing.table.DefaultTableModel;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

/**
 * Choosing must never lose what was chosen before. Swing only handles clicks on a computer with a screen.
 */
@Tag("ui")
public class CheckTableTest {
    private CheckTable table;

    @BeforeEach
    public void createTable() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            table = new CheckTable(new DefaultTableModel(new String[] { "", "Name", "Enabled" }, 6)) {
                @Override
                protected boolean isForChoosing(int column) {
                    return column != 2;
                }
            };
            table.setSize(300, 6 * table.getRowHeight());
            table.doLayout();
        });
    }

    private void mouse(int type, int row, int column, int modifiers) throws Exception {
        Rectangle cell = table.getCellRect(row, column, true);
        Point point = new Point(cell.x + 5, cell.y + 5);
        Toolkit.getDefaultToolkit().getSystemEventQueue().postEvent(new MouseEvent(table, type,
            System.currentTimeMillis(), InputEvent.BUTTON1_DOWN_MASK | modifiers, point.x, point.y, 1, false,
            type == MouseEvent.MOUSE_DRAGGED ? MouseEvent.NOBUTTON : MouseEvent.BUTTON1));
    }

    private void click(int row, int column, int modifiers) throws Exception {
        mouse(MouseEvent.MOUSE_PRESSED, row, column, modifiers);
        mouse(MouseEvent.MOUSE_RELEASED, row, column, modifiers);
    }

    private void check(int... rows) throws Exception {
        AtomicReference<int[]> chosen = new AtomicReference<>();
        SwingUtilities.invokeAndWait(() -> chosen.set(table.getSelectedRows()));
        assertArrayEquals(rows, chosen.get());
    }

    @Test
    public void clicksAddAndRemoveOneRow() throws Exception {
        click(1, 1, 0);
        click(4, 0, 0);
        check(1, 4);
        click(1, 1, 0);
        check(4);
    }

    @Test
    public void shiftAndDraggingKeepTheOthers() throws Exception {
        click(0, 1, 0);
        click(3, 1, 0);
        click(5, 1, InputEvent.SHIFT_DOWN_MASK);
        check(0, 3, 4, 5);
        mouse(MouseEvent.MOUSE_PRESSED, 1, 1, 0);
        mouse(MouseEvent.MOUSE_DRAGGED, 2, 1, 0);
        mouse(MouseEvent.MOUSE_RELEASED, 2, 1, 0);
        check(0, 1, 2, 3, 4, 5);
    }

    @Test
    public void otherColumnsDontChoose() throws Exception {
        click(1, 1, 0);
        click(2, 2, 0);
        check(1);
    }
}
