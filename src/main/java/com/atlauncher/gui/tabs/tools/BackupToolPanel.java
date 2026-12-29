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

import java.util.ArrayList;
import java.util.List;

import org.mini2Dx.gettext.GetText;

import com.atlauncher.App;
import com.atlauncher.data.Instance;
import com.atlauncher.data.Server;
import com.atlauncher.gui.dialogs.ProgressDialog;
import com.atlauncher.managers.DialogManager;
import com.atlauncher.managers.InstanceManager;
import com.atlauncher.managers.ServerManager;
import com.atlauncher.utils.OS;
import com.atlauncher.utils.Storage;

/**
 * Backs up every instance and server, one after the other
 */
public class BackupToolPanel extends AbstractToolPanel {
    public BackupToolPanel() {
        super(GetText.tr("Back Up Everything"),
            GetText.tr("Saves all instances and servers. What an instance's backup has in it is up to your settings."),
            GetText.tr("Back Up All"));

        LAUNCH_BUTTON.setEnabled(!InstanceManager.getInstances().isEmpty() || !ServerManager.getServers().isEmpty());
        LAUNCH_BUTTON.addActionListener(e -> backUp());
    }

    private void backUp() {
        List<Instance> instances = new ArrayList<>(InstanceManager.getInstances());
        List<Server> servers = new ArrayList<>(ServerManager.getServers());

        ProgressDialog<List<String>> progress = new ProgressDialog<>(GetText.tr("Back Up Everything"),
            instances.size() + servers.size(), GetText.tr("Back Up Everything"), App.launcher.getParent());
        progress.addThread(new Thread(() -> {
            List<String> failed = new ArrayList<>();
            for (Instance instance : instances) {
                if (progress.wasClosed) {
                    return;
                }
                progress.setLabel(GetText.tr("Backing Up {0}", instance.launcher.name));
                if (!instance.createBackup(App.settings.backupMode)) {
                    failed.add(instance.launcher.name);
                }
                progress.doneTask();
            }
            for (Server server : servers) {
                if (progress.wasClosed) {
                    return;
                }
                progress.setLabel(GetText.tr("Backing Up {0}", server.name));
                if (!server.createBackup()) {
                    failed.add(server.name);
                }
                progress.doneTask();
            }
            progress.setReturnValue(failed);
            progress.close();
        }));
        progress.start();

        List<String> failed = progress.getReturnValue();
        if (failed == null) {
            return;
        }

        if (failed.isEmpty()) {
            App.TOASTER.pop(GetText.tr("Backup is complete"));
            OS.openFileExplorer(Storage.getBackupsPath());
        } else {
            DialogManager.okDialog().setTitle(GetText.tr("Error making backup")).setType(DialogManager.ERROR)
                // #. {0} is a list of names
                .setContent(GetText.tr("These have no new backup: {0}. The console says why.",
                    String.join(", ", failed)))
                .show();
        }
    }
}
