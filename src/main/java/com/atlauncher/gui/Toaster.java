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

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.KeyboardFocusManager;
import java.awt.Rectangle;
import java.awt.Window;
import java.awt.event.ComponentAdapter;
import java.awt.event.ComponentEvent;
import java.awt.event.HierarchyEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.Arrays;

import javax.annotation.Nullable;
import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JDialog;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JLayeredPane;
import javax.swing.JPanel;
import javax.swing.RootPaneContainer;
import javax.swing.SwingConstants;
import javax.swing.SwingUtilities;
import javax.swing.Timer;
import javax.swing.UIManager;

import org.mini2Dx.gettext.GetText;

import com.atlauncher.App;
import com.atlauncher.gui.components.LineIcon;
import com.atlauncher.gui.components.TextLines;
import com.formdev.flatlaf.FlatClientProperties;

/**
 * Short messages in the bottom right corner of the launcher's window, for what needs no answer. They are a part of its window
 * and not one of their own, because on Wayland a program can't choose where its windows are, and they would be on top
 * of other programs.
 */
public final class Toaster {
    private static final int TIME = 5000;
    /**
     * Nobody should miss that something didn't work
     */
    private static final int ERROR_TIME = 12000;
    private static final int MAX_SHOWN = 4;
    private static final int LINE_LENGTH = 46;
    /**
     * So that all messages are equally wide
     */
    private static final int TEXT_WIDTH = 270;
    private static final int GAP = 8;
    /**
     * What a window needs for a message to fit in
     */
    private static final int MIN_WIDTH = 450;
    private static final int MIN_HEIGHT = 300;
    /**
     * The bar with the buttons at the bottom of the console and of other windows
     */
    private static final int BAR_HEIGHT = 50;
    /**
     * How often to look again if there is no window yet, twice a second
     */
    private static final int MAX_WAITS = 240;

    /**
     * Can be called on any thread
     */
    public void pop(String text) {
        SwingUtilities.invokeLater(() -> show(text, false, 0));
    }

    /**
     * Can be called on any thread
     */
    public void popError(String text) {
        SwingUtilities.invokeLater(() -> show(text, true, 0));
    }

    private static void show(String text, boolean isError, int waits) {
        RootPaneContainer window = getWindow();
        if (window == null) {
            // some messages are already there while the launcher starts
            if (waits < MAX_WAITS) {
                Timer later = new Timer(500, e -> show(text, isError, waits + 1));
                later.setRepeats(false);
                later.start();
            }
            return;
        }

        Stack stack = Stack.in(window.getLayeredPane());
        if (stack.getComponentCount() >= MAX_SHOWN) {
            stack.remove(0);
        }
        stack.add(new Toast(text, isError));
        stack.place();
    }

    /**
     * The window that is on top, because a big one like Edit Mods would hide what is shown in the launcher behind it
     */
    @Nullable
    private static RootPaneContainer getWindow() {
        Window window = KeyboardFocusManager.getCurrentKeyboardFocusManager().getActiveWindow();
        while (window != null && !hasSpace(window)) {
            window = window.getOwner();
        }
        if (window == null) {
            Window launcher = App.launcher == null ? null : App.launcher.getParent();
            window = launcher != null && hasSpace(launcher) ? launcher
                : App.console != null && hasSpace(App.console) ? App.console : null;
        }

        // the active one can be a small one in front of others, or none of ours
        Window top = window;
        while (top != null) {
            window = top;
            top = Arrays.stream(window.getOwnedWindows()).filter(Toaster::hasSpace).findFirst().orElse(null);
        }
        return (RootPaneContainer) window;
    }

    /**
     * Leaves out questions and the ones with only a progress bar, which close soon anyway
     */
    private static boolean hasSpace(Window window) {
        return (window instanceof JFrame || window instanceof JDialog) && window.isShowing()
            && window.getWidth() >= MIN_WIDTH && window.getHeight() >= MIN_HEIGHT;
    }

    /**
     * The messages of one window, the newest at the bottom
     */
    private static final class Stack extends JPanel {
        private Stack() {
            setLayout(new BoxLayout(this, BoxLayout.PAGE_AXIS));
            setOpaque(false);
            addHierarchyListener(e -> {
                if ((e.getChangeFlags() & HierarchyEvent.SHOWING_CHANGED) != 0 && !isShowing()) {
                    SwingUtilities.invokeLater(this::moveOn);
                }
            });
        }

        /**
         * Many windows say that something is saved and close
         */
        private void moveOn() {
            RootPaneContainer window = isShowing() || getComponentCount() == 0 ? null : getWindow();
            if (window != null) {
                Stack next = in(window.getLayeredPane());
                for (Component toast : getComponents()) {
                    next.add(toast);
                }
                next.place();
            }
        }

        private static Stack in(JLayeredPane pane) {
            for (Component child : pane.getComponents()) {
                if (child instanceof Stack) {
                    return (Stack) child;
                }
            }

            Stack stack = new Stack();
            pane.add(stack, JLayeredPane.POPUP_LAYER);
            pane.addComponentListener(new ComponentAdapter() {
                @Override
                public void componentResized(ComponentEvent e) {
                    stack.place();
                }
            });
            return stack;
        }

        /**
         * Where the page is, so that the menu beside it and the bar below it stay free
         */
        private Rectangle getPage() {
            Window window = SwingUtilities.getWindowAncestor(this);
            Component page = window instanceof LauncherFrame ? ((LauncherFrame) window).tabbedPane.getSelectedComponent()
                : null;
            return page == null ? new Rectangle(0, 0, getParent().getWidth(), getParent().getHeight() - BAR_HEIGHT)
                : SwingUtilities.convertRectangle(page.getParent(), page.getBounds(), getParent());
        }

        /**
         * Only as big as the messages, so that everything beside them can still be clicked
         */
        private void place() {
            Dimension size = getPreferredSize();
            Rectangle page = getPage();
            setBounds(page.x + page.width - size.width - 2 * GAP,
                Math.max(0, page.y + page.height - size.height - 2 * GAP), size.width, size.height);
            revalidate();
            getParent().repaint();
        }
    }

    /**
     * One message. A click closes it, and it stays while the mouse is on it.
     */
    private static final class Toast extends JPanel {
        private Toast(String text, boolean isError) {
            super(new BorderLayout());
            setOpaque(false);
            setAlignmentX(RIGHT_ALIGNMENT);
            setBorder(BorderFactory.createEmptyBorder(GAP, 0, 0, 0));

            // a copy, because a change of the theme would replace a colour that comes from the old one
            Color colour = new Color(UIManager.getColor(isError ? "CollapsiblePanel.error" : "Cube.block").getRGB());
            JPanel box = new JPanel(new BorderLayout(12, 0));
            box.putClientProperty(FlatClientProperties.STYLE_CLASS, "toast");
            box.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createCompoundBorder(
                    BorderFactory.createLineBorder(UIManager.getColor("Component.borderColor")),
                    BorderFactory.createMatteBorder(0, 4, 0, 0, colour)),
                BorderFactory.createEmptyBorder(12, 12, 12, 12)));

            JLabel icon = new JLabel((isError ? LineIcon.WARNING : LineIcon.CHECK).at(20));
            icon.setForeground(colour);
            box.add(icon, BorderLayout.WEST);

            TextLines lines = new TextLines();
            lines.setText(text.trim().replaceAll("\\s+", " "), LINE_LENGTH);
            JPanel middle = new JPanel(new BorderLayout());
            middle.setOpaque(false);
            middle.add(lines, BorderLayout.CENTER);
            middle.add(Box.createHorizontalStrut(TEXT_WIDTH), BorderLayout.SOUTH);
            box.add(middle, BorderLayout.CENTER);

            JLabel close = new JLabel(LineIcon.CLOSE.at(12));
            close.setForeground(UIManager.getColor("Label.disabledForeground"));
            close.setVerticalAlignment(SwingConstants.TOP);
            box.add(close, BorderLayout.EAST);
            add(box, BorderLayout.CENTER);

            box.setToolTipText(null);
            box.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            box.getAccessibleContext().setAccessibleName(text);
            box.getAccessibleContext().setAccessibleDescription(GetText.tr("Close"));

            Timer end = new Timer(isError ? ERROR_TIME : TIME, e -> close());
            end.setRepeats(false);
            end.start();
            box.addMouseListener(new MouseAdapter() {
                @Override
                public void mouseEntered(MouseEvent e) {
                    end.stop();
                }

                @Override
                public void mouseExited(MouseEvent e) {
                    end.restart();
                }

                @Override
                public void mousePressed(MouseEvent e) {
                    end.stop();
                    close();
                }
            });
        }

        private void close() {
            Stack stack = (Stack) getParent();
            if (stack != null) {
                stack.remove(this);
                stack.place();
            }
        }

        @Override
        public Dimension getMaximumSize() {
            return getPreferredSize();
        }
    }
}
