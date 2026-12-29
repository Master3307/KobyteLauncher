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

import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.GridLayout;

import javax.swing.BorderFactory;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.UIManager;

/**
 * One mod in a list: its name on the left, its versions in a column of their own, and less important things in grey.
 *
 * Names and versions come from other people, so none of the texts is read as HTML.
 */
public class ModRow extends JPanel {
    private final JPanel left = new JPanel(new BorderLayout(8, 0));

    /**
     * @param name a label, or a checkbox if the mod can be chosen
     */
    public ModRow(JComponent name) {
        super(new BorderLayout());
        setBorder(BorderFactory.createEmptyBorder(3, 5, 3, 5));
        setAlignmentX(LEFT_ALIGNMENT);

        name.putClientProperty("html.disable", true);
        left.add(name, BorderLayout.WEST);
        add(left, BorderLayout.CENTER);
    }

    public ModRow(String name) {
        this(new JLabel(name));
    }

    /**
     * @param before the installed version, null if there is none
     */
    public ModRow versions(String before, String after) {
        JPanel versions = new JPanel(new BorderLayout(6, 0));
        if (before != null && !before.equals(after)) {
            versions.add(grey(before + " →"), BorderLayout.WEST);
        }
        versions.add(plain(new JLabel(after)), BorderLayout.CENTER);

        // two halves, so that the versions of all rows start at the same place
        JPanel columns = new JPanel(new GridLayout(1, 2, 10, 0));
        columns.add(left);
        columns.add(versions);
        add(columns, BorderLayout.CENTER);
        return this;
    }

    /**
     * A word or two behind the name
     */
    public ModRow hint(String text) {
        left.add(grey(text), BorderLayout.CENTER);
        return this;
    }

    /**
     * A sentence below the name, over the whole width
     *
     * @param indent how far the name itself is from the left, for rows with a checkbox
     */
    public ModRow reason(String text, int indent) {
        JLabel label = grey(text);
        label.setBorder(BorderFactory.createEmptyBorder(1, indent, 0, 0));
        add(label, BorderLayout.SOUTH);
        return this;
    }

    /**
     * Puts buttons at the end of the row, for mods without versions
     */
    public ModRow buttons(Iterable<? extends JComponent> buttons) {
        JPanel panel = new JPanel(new FlowLayout(FlowLayout.TRAILING, 5, 0));
        buttons.forEach(button -> panel.add(plain(button)));
        add(panel, BorderLayout.EAST);
        return this;
    }

    private static JLabel grey(String text) {
        JLabel label = new JLabel(text);
        label.setForeground(UIManager.getColor("Label.disabledForeground"));
        plain(label);
        return label;
    }

    private static JComponent plain(JComponent component) {
        component.putClientProperty("html.disable", true);
        return component;
    }

    /**
     * Long names are cut off instead of making the list wider than its window
     */
    @Override
    public Dimension getPreferredSize() {
        return new Dimension(100, super.getPreferredSize().height);
    }

    /**
     * As wide as the list, but never higher than needed
     */
    @Override
    public Dimension getMaximumSize() {
        return new Dimension(Integer.MAX_VALUE, getPreferredSize().height);
    }
}
