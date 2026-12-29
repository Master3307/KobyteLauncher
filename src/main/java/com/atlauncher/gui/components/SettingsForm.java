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

import java.awt.Component;
import java.awt.GridBagConstraints;
import java.util.HashMap;
import java.util.Map;

import javax.swing.BorderFactory;
import javax.swing.BoxLayout;
import javax.swing.JLabel;
import javax.swing.JPanel;

/**
 * A page of settings in sections. The pages still add their parts as ATLauncher does, to a grid with labels in the
 * first column and fields in the next ones. This makes a {@link SettingRow} of each line, so that merging their changes
 * stays easy.
 */
public class SettingsForm extends Page {
    private final Map<String, JPanel> sections = new HashMap<>();
    private JPanel section;
    private SettingRow row;

    public SettingsForm() {
        setBorder(BorderFactory.createEmptyBorder(0, 10, 10, 10));
    }

    /**
     * What is added from here on goes into this section, which can be one from before
     */
    public void section(String title) {
        section = sections.computeIfAbsent(title, name -> {
            JPanel panel = new JPanel();
            panel.setLayout(new BoxLayout(panel, BoxLayout.PAGE_AXIS));
            panel.add(new SectionHeader(name));
            add(panel);
            return panel;
        });
    }

    /**
     * @param constraints where it would be in the grid
     */
    public void addPart(Component component, GridBagConstraints constraints) {
        if (constraints.gridx > 0) {
            row.addField(component);
        } else if (component instanceof JLabel) {
            row = new SettingRow((JLabel) component);
            section.add(row);
        } else {
            section.add(component);
        }
    }
}
