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

import com.atlauncher.FileSystem;
import com.atlauncher.managers.DialogManager;

public class DownloadClearerToolPanel extends AbstractToolPanel {

    public DownloadClearerToolPanel(ToolsViewModel viewModel) {
        super(GetText.tr("Download Clearer"),
            GetText.tr("Deletes the files kept from earlier downloads. Installing a pack can take longer afterwards."),
            GetText.tr("Clear Downloads"));

        Runnable updateSize = showSize(FileSystem.DOWNLOADS, FileSystem.FAILED_DOWNLOADS);
        LAUNCH_BUTTON.addActionListener(e -> {
            if (e.getSource() == LAUNCH_BUTTON) {
                viewModel.clearDownloads();
                updateSize.run();

                DialogManager.okDialog().setType(DialogManager.INFO).setTitle(GetText.tr("Success"))
                        .setContent(GetText.tr("Successfully cleared the downloads.")).show();
            }
        });
    }
}
