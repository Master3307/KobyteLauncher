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
package com.atlauncher.gui;

import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Image;
import java.awt.RenderingHints;
import java.awt.SystemTray;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;

import javax.swing.JMenuItem;
import javax.swing.JPopupMenu;
import javax.swing.JWindow;
import javax.swing.UIManager;

import org.mini2Dx.gettext.GetText;

import com.atlauncher.App;
import com.atlauncher.constants.Constants;
import com.atlauncher.network.Analytics;
import com.atlauncher.themes.Cube;

/**
 * The splash screen which shows when the launcher is started up and is loading it's stuff.
 */
public class SplashScreen extends JWindow {
    private static final int WIDTH = 576;
    private static final int HEIGHT = 192;
    private static final int TEXT_WIDTH = 312;

    private final Image cube = Cube.getIcon(128).getImage();
    private final ContextMenu CONTEXT_MENU = new ContextMenu();

    public SplashScreen() {
        this.setLayout(null);
        this.setSize(WIDTH, HEIGHT);
        this.setLocationRelativeTo(null);
        this.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseReleased(MouseEvent e) {
                if (e.getButton() == MouseEvent.BUTTON3) {
                    CONTEXT_MENU.show(SplashScreen.this, e.getX(), e.getY());
                }
            }
        });
        this.setAlwaysOnTop(false);
    }

    @Override
    public void paint(Graphics g) {
        // drawn here, so that it has the colours of the theme
        Graphics2D g2 = (Graphics2D) g;
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g2.setColor(UIManager.getColor("Panel.background"));
        g2.fillRect(0, 0, WIDTH, HEIGHT);
        g2.setColor(Cube.getBlock());
        g2.fillRect(0, HEIGHT - 4, WIDTH, 4);
        g2.drawImage(cube, 57, 32, null);
        g2.setColor(UIManager.getColor("Panel.foreground"));
        Font font = App.THEME.getTabFont();
        g2.setFont(font.deriveFont(font.getSize2D() * TEXT_WIDTH
            / g2.getFontMetrics(font).stringWidth(Constants.LAUNCHER_NAME)));
        g2.drawString(Constants.LAUNCHER_NAME, 206, 112);
    }

    /**
     * Closes and disposes of the splash screen.
     */
    public void close() {
        this.setVisible(false);
        this.dispose();
    }

    /**
     * The context menu which is shows on right click for the splash screen image, giving a force quit option.
     */
    private static final class ContextMenu extends JPopupMenu {
        public ContextMenu() {
            super();

            // no idea why, but this fixes some weird bottom and right margin
            setLightWeightPopupEnabled(false);

            JMenuItem forceQuit = new JMenuItem(GetText.tr("Force quit"));
            forceQuit.addActionListener(e -> {
                try {
                    if (SystemTray.isSupported()) {
                        SystemTray.getSystemTray().remove(App.trayIcon);
                    }
                } catch (Exception ignored) {
                    // ignored
                }

                Analytics.endSession();
                System.exit(0);
            });
            add(forceQuit);
        }
    }
}
