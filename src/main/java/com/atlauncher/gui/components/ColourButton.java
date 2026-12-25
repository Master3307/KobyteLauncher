/*
 * Kobyte Launcher, a fork of ATLauncher - https://github.com/Master3307/KobyteLauncher
 * Copyright (C) 2026 Kobyte Launcher contributors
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

import java.awt.Color;
import java.awt.Component;
import java.awt.Graphics;
import java.awt.event.ActionListener;
import java.util.function.Consumer;
import java.util.function.Supplier;

import javax.swing.Icon;
import javax.swing.JButton;
import javax.swing.JColorChooser;
import javax.swing.JMenuItem;
import javax.swing.JPopupMenu;
import javax.swing.SwingUtilities;

import org.mini2Dx.gettext.GetText;

/** Shows a colour and a menu with others: basic ones, any other, or the one of the theme (null). */
public final class ColourButton extends JButton {
    /**
     * @param text the button's text, also the title of the window with all colours
     * @param current what is shown at the moment, asked each time the button is drawn
     * @param onPick gets the new colour, or null for the theme's
     */
    public ColourButton(String text, Supplier<Color> current, Consumer<Color> onPick) {
        super(text, new Swatch(current));

        JPopupMenu menu = new JPopupMenu();
        add(menu, GetText.tr("From The Theme"), null, e -> onPick.accept(null));
        menu.addSeparator();
        // the same as on the website, see website/src/colours.ts
        String[] names = { GetText.tr("Red"), GetText.tr("Orange"), GetText.tr("Yellow"), GetText.tr("Green"),
            GetText.tr("Teal"), GetText.tr("Light Blue"), GetText.tr("Blue"), GetText.tr("Purple"), GetText.tr("Pink"),
            GetText.tr("Brown"), GetText.tr("White"), GetText.tr("Black") };
        int[] colours = { 0xE02B2B, 0xF57900, 0xF2B600, 0x1F9D45, 0x0FA796, 0x1AA7EC, 0x2563EB, 0x7C3AED, 0xE0389A,
            0x8B5A2B, 0xF0F0F0, 0x262626 };
        for (int i = 0; i < names.length; i++) {
            Color colour = new Color(colours[i]);
            add(menu, names[i], new Swatch(() -> colour), e -> onPick.accept(colour));
        }
        menu.addSeparator();
        add(menu, GetText.tr("Any Colour") + "...", null, e -> {
            Color colour = JColorChooser.showDialog(this, text, current.get());
            if (colour != null) {
                onPick.accept(colour);
            }
        });

        addActionListener(e -> {
            // it isn't part of the window until it opens, so a new theme doesn't reach it
            SwingUtilities.updateComponentTreeUI(menu);
            menu.show(this, 0, getHeight());
        });
    }

    private static void add(JPopupMenu menu, String text, Icon icon, ActionListener onClick) {
        JMenuItem item = new JMenuItem(text, icon);
        item.addActionListener(onClick);
        menu.add(item);
    }

    /**
     * A small square in a colour.
     */
    private static final class Swatch implements Icon {
        private final Supplier<Color> colour;

        private Swatch(Supplier<Color> colour) {
            this.colour = colour;
        }

        @Override
        public void paintIcon(Component c, Graphics g, int x, int y) {
            g.setColor(colour.get());
            g.fillRect(x, y, getIconWidth(), getIconHeight());
            g.setColor(Color.GRAY);
            g.drawRect(x, y, getIconWidth() - 1, getIconHeight() - 1);
        }

        @Override
        public int getIconWidth() {
            return 16;
        }

        @Override
        public int getIconHeight() {
            return 16;
        }
    }
}
