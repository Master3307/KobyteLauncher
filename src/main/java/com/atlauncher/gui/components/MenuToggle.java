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

import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JPopupMenu;
import javax.swing.MenuSelectionManager;
import javax.swing.SwingUtilities;
import javax.swing.event.PopupMenuEvent;
import javax.swing.event.PopupMenuListener;

/**
 * Opens a menu below a button, and closes it when the button is clicked again. Without this Swing closes the menu
 * before the button hears of the click, so the button would open it again at once.
 */
public final class MenuToggle {
    /**
     * Tells Swing not to close menus itself for clicks on this component. Its value is only known to dropdowns.
     */
    private static final String KEEP_OPEN = "doNotCancelPopup";
    private static final String OPEN_MENU = "MenuToggle.open";

    private MenuToggle() {
    }

    public static boolean isOpen(JComponent button) {
        return button.getClientProperty(OPEN_MENU) != null;
    }

    /**
     * Opens the menu below the button, or closes it if it is open
     */
    public static void toggle(JComponent button, JPopupMenu menu) {
        if (isOpen(button)) {
            MenuSelectionManager.defaultManager().clearSelectedPath();
            return;
        }
        button.putClientProperty(OPEN_MENU, menu);
        button.putClientProperty(KEEP_OPEN, new JComboBox<>().getClientProperty(KEEP_OPEN));
        menu.addPopupMenuListener(new PopupMenuListener() {
            @Override
            public void popupMenuWillBecomeVisible(PopupMenuEvent e) {
                button.repaint();
            }

            @Override
            public void popupMenuWillBecomeInvisible(PopupMenuEvent e) {
                button.putClientProperty(OPEN_MENU, null);
                button.putClientProperty(KEEP_OPEN, null);
                menu.removePopupMenuListener(this);
                button.repaint();
            }

            @Override
            public void popupMenuCanceled(PopupMenuEvent e) {
                // it becomes invisible after this
            }
        });
        // it isn't part of the window until it opens, so a new theme doesn't reach it
        SwingUtilities.updateComponentTreeUI(menu);
        menu.show(button, 0, button.getHeight());
    }
}
