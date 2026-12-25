/*
 * ATLauncher - https://github.com/ATLauncher/ATLauncher
 * Copyright (C) 2026 ATLauncher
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
package com.atlauncher.gui.tabs.tools;

import java.io.IOException;
import javax.swing.JCheckBox;
import javax.swing.JOptionPane;

import org.mini2Dx.gettext.GetText;

import com.atlauncher.data.minecraft.loaders.ProcessorCache;
import com.atlauncher.managers.LogManager;

public class InstallerCacheToolPanel extends AbstractToolPanel {
    public InstallerCacheToolPanel() {
        super(GetText.tr("Installer Cache"),
            GetText.tr("Forge and NeoForge build their files again on the next install. Your instances stay."),
            GetText.tr("Clear Cache"));

        JCheckBox neoForge = new JCheckBox("NeoForge", true);
        JCheckBox forge = new JCheckBox("Forge", true);
        OPTIONS_PANEL.add(neoForge);
        OPTIONS_PANEL.add(forge);
        LAUNCH_BUTTON.addActionListener(e -> {
            if (!forge.isSelected() && !neoForge.isSelected()) {
                JOptionPane.showMessageDialog(this, GetText.tr("Select at least one loader."));
                return;
            }
            try {
                boolean cleared = ProcessorCache.clear(forge.isSelected(), neoForge.isSelected());
                JOptionPane.showMessageDialog(this, cleared ? GetText.tr("Installer cache cleared.")
                        : GetText.tr("An installation is in progress. Try again when it finishes."));
            } catch (IOException | SecurityException ex) {
                LogManager.logStackTrace(ex);
                JOptionPane.showMessageDialog(this, GetText.tr("Could not clear all installer records. Check the console."));
            }
        });
    }
}
