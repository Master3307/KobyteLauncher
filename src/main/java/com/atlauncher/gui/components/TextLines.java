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

import java.awt.GridLayout;

import javax.swing.JLabel;
import javax.swing.JPanel;

/**
 * A text over several lines. A label with HTML could do that too, but Swing needs about a millisecond for each of them,
 * which is noticeable on pages with many texts.
 */
public class TextLines extends JPanel {
    public TextLines() {
        super(new GridLayout(0, 1));
        setOpaque(false);
    }

    /**
     * @param width how many letters fit into a line
     */
    public void setText(String text, int width) {
        removeAll();
        for (String paragraph : text.split("\n")) {
            StringBuilder line = new StringBuilder();
            for (String word : paragraph.split(" ")) {
                if (line.length() > 0 && line.length() + word.length() >= width) {
                    addLine(line.toString());
                    line.setLength(0);
                }
                line.append(line.length() > 0 ? " " : "").append(word);
            }
            addLine(line.toString());
        }
        revalidate();
    }

    private void addLine(String text) {
        JLabel label = new JLabel(text);
        // names of mods and files come from others
        label.putClientProperty("html.disable", true);
        label.setEnabled(isEnabled());
        add(label);
    }

    @Override
    public void setEnabled(boolean enabled) {
        super.setEnabled(enabled);
        for (int i = 0; i < getComponentCount(); i++) {
            getComponent(i).setEnabled(enabled);
        }
    }
}
