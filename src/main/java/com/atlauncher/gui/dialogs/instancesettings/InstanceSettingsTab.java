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
package com.atlauncher.gui.dialogs.instancesettings;

import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.GridBagConstraints;

import javax.swing.JPanel;

import com.atlauncher.gui.components.SettingsForm;

/**
 * Makes the settings of an instance look like those of the launcher
 */
abstract class InstanceSettingsTab extends JPanel {
    private final SettingsForm form = new SettingsForm();

    InstanceSettingsTab() {
        super(new BorderLayout());
        add(form.inScroller(), BorderLayout.CENTER);
    }

    /**
     * What is added from here on goes into this section, which can be one from before
     */
    final void section(String title) {
        form.section(title);
    }

    @Override
    protected final void addImpl(Component component, Object constraints, int index) {
        if (constraints instanceof GridBagConstraints) {
            form.addPart(component, (GridBagConstraints) constraints);
        } else {
            super.addImpl(component, constraints, index);
        }
    }
}
