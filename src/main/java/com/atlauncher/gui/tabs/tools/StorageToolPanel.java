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
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.stream.Collectors;

import org.mini2Dx.gettext.GetText;

import com.atlauncher.FileSystem;
import com.atlauncher.utils.OS;
import com.atlauncher.utils.Storage;

/**
 * Says which part of the launcher takes how much space
 */
public class StorageToolPanel extends AbstractToolPanel {
    public StorageToolPanel() {
        super(GetText.tr("Storage"), GetText.tr("Adding up..."), GetText.tr("Open Folder"));

        Map<String, Path[]> parts = new LinkedHashMap<>();
        parts.put(GetText.tr("Instances"), new Path[] { FileSystem.INSTANCES });
        parts.put(GetText.tr("Servers"), new Path[] { FileSystem.SERVERS });
        parts.put(GetText.tr("Backups"), new Path[] { Storage.getBackupsPath() });
        parts.put(GetText.tr("Minecraft's files"), new Path[] { FileSystem.ASSETS, FileSystem.LIBRARIES });
        parts.put("Java", new Path[] { FileSystem.RUNTIMES });
        parts.put(GetText.tr("Downloads"), new Path[] { FileSystem.DOWNLOADS });

        inBackground(() -> parts.entrySet().stream()
            .map(part -> part.getKey() + ": " + Storage.format(Storage.size(part.getValue())).replace(' ', '\u00a0'))
            .collect(Collectors.joining(", ")), this::setDescription);

        LAUNCH_BUTTON.addActionListener(e -> OS.openFileExplorer(FileSystem.BASE_DIR));
    }
}
