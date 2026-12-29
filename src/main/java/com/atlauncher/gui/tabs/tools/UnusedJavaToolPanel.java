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

import java.nio.file.Path;
import java.util.List;

import javax.swing.JLabel;

import org.mini2Dx.gettext.GetText;

import com.atlauncher.App;
import com.atlauncher.managers.ActivityLog;
import com.atlauncher.utils.FileUtils;
import com.atlauncher.utils.Storage;

/**
 * Deletes the Java versions that no instance or server needs
 */
public class UnusedJavaToolPanel extends AbstractToolPanel {
    private final JLabel size = new JLabel();

    public UnusedJavaToolPanel() {
        super(GetText.tr("Unused Java"),
            GetText.tr("Deletes the Java versions that no instance needs. New instances download theirs again."),
            GetText.tr("Delete Java"));

        OPTIONS_PANEL.add(size);
        LAUNCH_BUTTON.setEnabled(false);
        LAUNCH_BUTTON.addActionListener(e -> {
            LAUNCH_BUTTON.setEnabled(false);
            inBackground(() -> {
                // looked up again, because an instance could have been added since the page opened
                List<Path> unused = Storage.getUnusedJava();
                ActivityLog.CLEAN_UP.write("Deleting unused Java " + unused);
                return unused != null && unused.stream().allMatch(FileUtils::delete);
            }, deleted -> {
                if (deleted) {
                    App.TOASTER.pop(GetText.tr("Unused Java deleted"));
                } else {
                    App.TOASTER.popError(GetText.tr("Couldn't delete all of it"));
                }
                update();
            });
        });
        update();
    }

    private void update() {
        inBackground(() -> {
            List<Path> unused = Storage.getUnusedJava();
            return unused == null ? 0 : Storage.size(unused.toArray(new Path[0]));
        }, bytes -> {
            size.setText(Storage.format(bytes));
            LAUNCH_BUTTON.setEnabled(bytes > 0);
        });
    }
}
