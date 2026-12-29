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

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import org.mini2Dx.gettext.GetText;

import com.atlauncher.App;
import com.atlauncher.compat.ModUpdates;
import com.atlauncher.data.DisableableMod;
import com.atlauncher.data.Instance;
import com.atlauncher.data.ModManagement;
import com.atlauncher.gui.dialogs.ModUpdatesDialog;
import com.atlauncher.managers.InstanceManager;

/**
 * Looks for mod updates in every instance at once
 */
public class ModUpdatesToolPanel extends AbstractToolPanel {
    public ModUpdatesToolPanel() {
        super(GetText.tr("Mod Updates"),
            GetText.tr("Finds updates for the mods of all instances, and only picks versions that work together."),
            GetText.tr("Check All"));

        Map<ModManagement, List<DisableableMod>> mods = new LinkedHashMap<>();
        for (Instance instance : InstanceManager.getInstances()) {
            List<DisableableMod> updatable = instance.getMods().stream().filter(ModUpdates::canUpdate)
                .collect(Collectors.toList());
            if (!updatable.isEmpty()) {
                mods.put(instance, updatable);
            }
        }

        LAUNCH_BUTTON.setEnabled(!mods.isEmpty());
        LAUNCH_BUTTON.addActionListener(e -> ModUpdatesDialog.check(App.launcher.getParent(), mods));
    }
}
