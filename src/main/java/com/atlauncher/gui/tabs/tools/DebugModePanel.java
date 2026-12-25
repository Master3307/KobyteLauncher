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
package com.atlauncher.gui.tabs.tools;

import org.mini2Dx.gettext.GetText;

public class DebugModePanel extends AbstractToolPanel {

    public DebugModePanel(ToolsViewModel viewModel) {
        super(GetText.tr("Debug Mode"),
            GetText.tr("Restarts the launcher so that it writes more into the console. Helps to find the cause of a problem."),
            GetText.tr("Restart"));

        LAUNCH_BUTTON.setEnabled(viewModel.isLaunchInDebugEnabled());

        LAUNCH_BUTTON.addActionListener(e -> viewModel.launchInDebug());
    }
}
