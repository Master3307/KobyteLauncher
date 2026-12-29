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
package com.atlauncher.gui.tabs.tools;

import org.mini2Dx.gettext.GetText;

import com.atlauncher.App;
import com.atlauncher.utils.OS;

/**
 * Copies what a bug report needs
 */
public class SystemInfoToolPanel extends AbstractToolPanel {
    public SystemInfoToolPanel(ToolsViewModel viewModel) {
        super(GetText.tr("System Info"),
            GetText.tr("Copies your launcher version, system, Java, memory and graphics card for a bug report."),
            GetText.tr("Copy"));

        LAUNCH_BUTTON.addActionListener(e -> inBackground(viewModel::getSystemInfo, info -> {
            OS.copyToClipboard(info);
            App.TOASTER.pop(GetText.tr("Copied to clipboard"));
        }));
    }
}
