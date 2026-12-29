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
package com.atlauncher.utils;

import java.awt.Dialog;
import java.awt.FileDialog;
import java.awt.Frame;
import java.awt.Window;
import java.io.File;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;

import javax.swing.JFileChooser;

import org.mini2Dx.gettext.GetText;

import com.atlauncher.App;
import com.atlauncher.FileSystem;
import com.atlauncher.dbus.DBusUtils;
import com.atlauncher.managers.DialogManager;

/**
 * Asks for files or folders, with the window that fits the system and the user's settings.
 */
public final class FilePicker {
    private FilePicker() {}

    /**
     * @return what the user chose, empty if nothing
     */
    public static List<Path> open(Window parent, boolean isFolder) {
        File[] found;
        if (OS.isUsingFlatpak()) {
            found = DBusUtils.selectFiles(isFolder);
        } else if (App.settings.useNativeFilePicker && !isFolder) { // Java's native one can't choose folders
            FileDialog dialog = createNative(parent, GetText.tr("Select file/s"), FileDialog.LOAD);
            dialog.setMultipleMode(true);
            dialog.setVisible(true);
            found = dialog.getFiles();
        } else {
            JFileChooser chooser = new JFileChooser(FileSystem.getUserDownloadsPath().toFile());
            chooser.setFileSelectionMode(isFolder ? JFileChooser.DIRECTORIES_ONLY : JFileChooser.FILES_ONLY);
            chooser.setMultiSelectionEnabled(true);
            found = chooser.showOpenDialog(parent) == JFileChooser.APPROVE_OPTION ? chooser.getSelectedFiles()
                : new File[0];
        }
        return Arrays.stream(found).map(File::toPath).collect(Collectors.toList());
    }

    /**
     * Asks before replacing a file
     *
     * @param extension is added if the user leaves it away
     * @return null if the user doesn't want to anymore
     */
    public static Path save(Window parent, String name, String extension) {
        File file;
        if (OS.isUsingFlatpak()) {
            File[] folder = DBusUtils.selectFiles(true);
            file = folder.length == 0 ? null : new File(folder[0], name + extension);
        } else if (App.settings.useNativeFilePicker) {
            FileDialog dialog = createNative(parent, GetText.tr("Save"), FileDialog.SAVE);
            dialog.setFile(name + extension);
            dialog.setVisible(true);
            file = dialog.getFile() == null ? null : new File(dialog.getDirectory(), dialog.getFile());
        } else {
            JFileChooser chooser = new JFileChooser(FileSystem.getUserDownloadsPath().toFile());
            chooser.setSelectedFile(new File(chooser.getCurrentDirectory(), name + extension));
            file = chooser.showSaveDialog(parent) == JFileChooser.APPROVE_OPTION ? chooser.getSelectedFile() : null;
        }

        if (file == null) {
            return null;
        }
        if (!file.getName().endsWith(extension)) {
            file = new File(file.getPath() + extension);
        }
        if (file.exists() && DialogManager.yesNoDialog().setParent(parent).setTitle(GetText.tr("Replace File?"))
            .setContent(GetText.tr("{0} is already there. Replace it?", file.getName()))
            .setType(DialogManager.WARNING).show() != DialogManager.YES_OPTION) {
            return null;
        }
        return file.toPath();
    }

    private static FileDialog createNative(Window parent, String title, int mode) {
        return parent instanceof Dialog ? new FileDialog((Dialog) parent, title, mode)
            : new FileDialog((Frame) parent, title, mode);
    }
}
