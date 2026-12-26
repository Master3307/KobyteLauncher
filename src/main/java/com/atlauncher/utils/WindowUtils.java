/*
 * ATLauncher - https://github.com/ATLauncher/ATLauncher
 * Copyright (C) 2013-2022 ATLauncher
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
package com.atlauncher.utils;

import java.awt.Dimension;
import java.awt.Window;
import java.awt.event.KeyEvent;
import java.awt.event.WindowEvent;

import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JDialog;
import javax.swing.KeyStroke;

public class WindowUtils {

    private static final int HEIGHT_PADDING = 20;
    private static final int WIDTH_PADDING = 50;

    /**
     * For small windows with a few fields: Enter presses the main button, Escape closes, and everything has enough space
     */
    public static void finishForm(JDialog window, JButton main) {
        window.getRootPane().setDefaultButton(main);
        closeOnEscape(window);
        resizeForContent(window);
        window.setLocationRelativeTo(window.getParent());
    }

    /**
     * Does the same as the button for closing in the title
     */
    public static void closeOnEscape(JDialog window) {
        window.getRootPane().registerKeyboardAction(
            e -> window.dispatchEvent(new WindowEvent(window, WindowEvent.WINDOW_CLOSING)),
            KeyStroke.getKeyStroke(KeyEvent.VK_ESCAPE, 0), JComponent.WHEN_IN_FOCUSED_WINDOW);
    }

    public static void resizeForContent(Window window) {
        resizeForContent(window, true);
    }

    public static void resizeForContent(Window window, boolean addPadding) {
        window.pack();

        if (addPadding) {
            Dimension preferredSize = window.getPreferredSize();
            window.setSize(new Dimension(preferredSize.width + WIDTH_PADDING,
                    preferredSize.height + HEIGHT_PADDING));
        } else {
            window.setSize(window.getPreferredSize());
        }
    }

}
