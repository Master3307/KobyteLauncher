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
package com.atlauncher.gui;

import java.awt.Dialog.ModalityType;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;
import java.util.function.Supplier;
import java.util.stream.Collectors;

import javax.swing.JDialog;
import javax.swing.SwingUtilities;

import com.atlauncher.data.ModManagement;
import com.atlauncher.utils.WindowUtils;

/**
 * Windows that stay open beside the launcher, so that everything behind them can still be used. Only for windows that
 * save each change at once. Questions, forms with a save button and running work still block the launcher.
 */
public final class SideWindows {
    private static final List<Entry> OPEN = new ArrayList<>();

    private static final class Entry {
        private final String name;
        /**
         * Null if the window is about all packs
         */
        private final ModManagement pack;
        private final JDialog window;

        private Entry(String name, ModManagement pack, JDialog window) {
            this.name = name;
            this.pack = pack;
            this.window = window;
        }
    }

    private SideWindows() {
    }

    /**
     * Shows a window, or brings it to the front if it is open already. Two of the same would not know what the other
     * one changed. Only for Swing's thread.
     *
     * @param pack what it is about, or null for all packs. The window closes when that is deleted, renamed or replaced.
     * @param create may return null if there is nothing to show after all
     * @param onClosed called after the user is done
     */
    public static void open(String name, ModManagement pack, Supplier<JDialog> create, Runnable onClosed) {
        for (Entry entry : OPEN) {
            if (entry.name.equals(name) && entry.pack == pack) {
                entry.window.toFront();
                entry.window.requestFocus();
                return;
            }
        }

        JDialog window = create.get();
        if (window == null) {
            return;
        }
        Entry entry = new Entry(name, pack, window);
        OPEN.add(entry);
        window.setModalityType(ModalityType.MODELESS);
        window.setDefaultCloseOperation(JDialog.DISPOSE_ON_CLOSE);
        window.addWindowListener(new WindowAdapter() {
            @Override
            public void windowClosed(WindowEvent e) {
                // it can come twice
                if (OPEN.remove(entry)) {
                    onClosed.run();
                }
            }
        });
        // like a click on its close button, so that a window can still ask whether to save
        WindowUtils.closeOnEscape(window);
        window.setVisible(true);
    }

    /**
     * For a window that is opened again with something else in it. Only for Swing's thread.
     */
    public static void closeAll(String name) {
        dispose(entry -> entry.name.equals(name));
    }

    /**
     * Closes everything that shows this pack, because it is about to change below the window. From any thread. Nobody
     * is told, because they would save what they know about the old pack.
     */
    public static void close(ModManagement pack) {
        SwingUtilities.invokeLater(() -> dispose(entry -> entry.pack == null || entry.pack == pack));
    }

    private static void dispose(Predicate<Entry> which) {
        List<Entry> entries = OPEN.stream().filter(which).collect(Collectors.toList());
        OPEN.removeAll(entries);
        entries.forEach(entry -> entry.window.dispose());
    }
}
