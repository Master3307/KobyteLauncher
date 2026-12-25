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
package com.atlauncher.gui.tabs.settings;

import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.GridBagConstraints;
import java.util.HashMap;
import java.util.Map;

import javax.swing.BorderFactory;
import javax.swing.BoxLayout;
import javax.swing.ImageIcon;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.border.Border;

import com.atlauncher.App;
import com.atlauncher.gui.components.Page;
import com.atlauncher.gui.components.SectionHeader;
import com.atlauncher.gui.components.SettingRow;
import com.atlauncher.gui.panels.HierarchyPanel;
import com.atlauncher.gui.tabs.Tab;
import com.atlauncher.utils.Utils;

public abstract class AbstractSettingsTab extends HierarchyPanel implements Tab {
    final ImageIcon HELP_ICON = Utils.getIconImage(App.THEME.getIconPath("question"));
    final ImageIcon ERROR_ICON = Utils.getIconImage(App.THEME.getIconPath("error"));
    final ImageIcon WARNING_ICON = Utils.getIconImage(App.THEME.getIconPath("warning"));

    final Border RESTART_BORDER = BorderFactory.createEmptyBorder(0, 0, 0, 5);

    final GridBagConstraints gbc;

    private final Map<String, JPanel> sections = new HashMap<>();
    private Page page;
    private JPanel section;
    private SettingRow row;

    public AbstractSettingsTab() {
        setLayout(new BorderLayout());
        this.gbc = new GridBagConstraints();
    }

    /**
     * What is added from here on goes into this section, which can be one from before. Without it, the whole tab is one
     * section with the tab's title.
     */
    final void section(String title) {
        if (getComponentCount() == 0) {
            sections.clear();
            page = new Page();
            page.setBorder(BorderFactory.createEmptyBorder(0, 10, 10, 10));
            super.addImpl(page.inScroller(), BorderLayout.CENTER, -1);
        }

        section = sections.computeIfAbsent(title, name -> {
            JPanel panel = new JPanel();
            panel.setLayout(new BoxLayout(panel, BoxLayout.PAGE_AXIS));
            panel.add(new SectionHeader(name));
            page.add(panel);
            return panel;
        });
    }

    /**
     * The tabs still add their parts as ATLauncher does, to a grid with labels in the first column and fields in the
     * next ones. This makes a {@link SettingRow} of each line, so that merging their changes stays easy.
     */
    @Override
    protected final void addImpl(Component component, Object constraints, int index) {
        if (!(constraints instanceof GridBagConstraints)) {
            super.addImpl(component, constraints, index);
            return;
        }

        if (getComponentCount() == 0) {
            section(getTitle());
        }

        if (((GridBagConstraints) constraints).gridx > 0) {
            row.addField(component);
        } else if (component instanceof JLabel) {
            row = new SettingRow((JLabel) component);
            section.add(row);
        } else {
            section.add(component);
        }
    }
}
