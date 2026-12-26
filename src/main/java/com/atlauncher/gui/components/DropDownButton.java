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
package com.atlauncher.gui.components;

import java.awt.AlphaComposite;
import java.awt.BasicStroke;
import java.awt.Dimension;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Insets;
import java.awt.RenderingHints;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.event.MouseListener;

import javax.swing.JButton;
import javax.swing.JPopupMenu;
import javax.swing.UIManager;


public class DropDownButton extends JButton {
    private final boolean isSeparated;

    public DropDownButton(String label, JPopupMenu popupMenu) {
        this(label, popupMenu, false, null);
    }

    public DropDownButton(String label, JPopupMenu popupMenu, boolean isSeparated, MouseListener l) {
        super(label);
        this.isSeparated = isSeparated;

        // space for the arrow, which comes on top of the usual margin
        setMargin(new Insets(2, 14, 2, 30));

        addMouseListener(new MouseAdapter() {
            @Override
            public void mousePressed(MouseEvent e) {
                if (isSeparated && e.getX() < getWidth() - 24 && l != null) {
                    if (MenuToggle.isOpen(DropDownButton.this)) {
                        MenuToggle.toggle(DropDownButton.this, popupMenu);
                    }
                    l.mousePressed(e);
                } else {
                    popupMenu.setPreferredSize(new Dimension(Math.max(getWidth(), popupMenu.getPreferredSize().width),
                            popupMenu.getPreferredSize().height));
                    MenuToggle.toggle(DropDownButton.this, popupMenu);
                }
            }
        });
    }

    @Override
    public void paint(Graphics g) {
        super.paint(g);

        // in the colour of the text, because a picture can't be seen on every button
        Graphics2D g2 = (Graphics2D) g.create();
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g2.setStroke(new BasicStroke(1.5f));
        g2.setColor(isEnabled() ? getForeground() : UIManager.getColor("Button.disabledText"));
        int x = getWidth() - 13;
        int y = getHeight() / 2;
        int height = MenuToggle.isOpen(this) ? -2 : 2;
        if (UIManager.getBoolean("Launcher.originalLayout")) {
            g2.fillPolygon(new int[] { x - 5, x, x + 5 }, new int[] { y - height, y + height + height / 2, y - height }, 3);
        } else {
            g2.drawPolyline(new int[] { x - 4, x, x + 4 }, new int[] { y - height, y + height, y - height }, 3);
        }

        if (isSeparated) {
            g2.setComposite(AlphaComposite.SrcOver.derive(0.35f));
            g2.fillRect(getWidth() - 25, 5, 1, getHeight() - 10);
        }
        g2.dispose();
    }
}
