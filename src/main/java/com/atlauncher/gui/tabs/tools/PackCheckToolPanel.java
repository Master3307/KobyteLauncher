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

import java.util.Comparator;

import org.mini2Dx.gettext.GetText;

import com.atlauncher.App;
import com.atlauncher.data.Instance;
import com.atlauncher.gui.dialogs.PackCheckDialog;
import com.atlauncher.managers.InstanceManager;

/**
 * Checks the instance that was played last. The window has a list with the others.
 */
public class PackCheckToolPanel extends AbstractToolPanel {
    public PackCheckToolPanel() {
        super(GetText.tr("Pack Check"),
            GetText.tr("Looks for crashes, missing mods, broken files and settings, damaged worlds and keys that are used twice, and offers to fix them."),
            GetText.tr("Check Pack"));

        LAUNCH_BUTTON.setEnabled(!InstanceManager.getInstances().isEmpty());
        LAUNCH_BUTTON.addActionListener(e -> InstanceManager.getInstances().stream()
            .max(Comparator.comparing(Instance::getLastPlayedOrEpoch))
            .ifPresent(instance -> PackCheckDialog.show(App.launcher.getParent(), instance)));
    }
}
