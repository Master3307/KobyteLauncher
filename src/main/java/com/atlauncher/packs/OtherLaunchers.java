/*
 * Kobyte Launcher, a fork of ATLauncher - https://github.com/Master3307/KobyteLauncher
 * Copyright (C) 2026 Kobyte Launcher contributors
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
package com.atlauncher.packs;

import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import com.atlauncher.FileSystem;
import com.atlauncher.utils.OS;

/**
 * Where other launchers on this computer keep their instances. They are only read, never changed.
 */
public final class OtherLaunchers {
    private OtherLaunchers() {}

    /**
     * Reads a few files of every instance, so not for the event thread
     *
     * @return the instances of each launcher that has any
     */
    public static Map<String, List<FoundPack>> find() {
        Map<String, List<FoundPack>> found = new LinkedHashMap<>();
        getFolders().forEach((name, folders) -> {
            List<FoundPack> packs = new ArrayList<>();
            for (Path folder : folders) {
                if (Files.isDirectory(folder) && !folder.equals(FileSystem.INSTANCES)) {
                    packs.addAll(FoundPack.readAll(folder));
                }
            }
            if (!packs.isEmpty()) {
                found.put(name, packs);
            }
        });
        return found;
    }

    private static Map<String, List<Path>> getFolders() {
        Path home = Paths.get(System.getProperty("user.home"));
        List<Path> data = new ArrayList<>();
        if (OS.isWindows()) {
            for (String variable : new String[] { "APPDATA", "LOCALAPPDATA" }) {
                if (System.getenv(variable) != null) {
                    data.add(Paths.get(System.getenv(variable)));
                }
            }
        } else if (OS.isMac()) {
            data.add(home.resolve("Library/Application Support"));
        } else {
            data.add(home.resolve(".local/share"));
            for (String id : new String[] { "org.prismlauncher.PrismLauncher", "com.atlauncher.ATLauncher",
                "com.modrinth.ModrinthApp", "io.gdevs.GDLauncher" }) {
                data.add(home.resolve(".var/app").resolve(id).resolve("data"));
            }
        }

        Map<String, List<Path>> folders = new LinkedHashMap<>();
        for (Path folder : data) {
            add(folders, "Prism Launcher", folder.resolve("PrismLauncher/instances"));
            add(folders, "MultiMC", folder.resolve("multimc/instances"));
            add(folders, "PolyMC", folder.resolve("PolyMC/instances"));
            add(folders, "ATLauncher", folder.resolve("atlauncher/instances"));
            add(folders, "Modrinth App", folder.resolve("ModrinthApp/profiles"));
            add(folders, "GDLauncher", folder.resolve("gdlauncher_carbon/data/instances"));
        }
        // the Flatpak has no folder of its own name in its data
        add(folders, "ATLauncher", home.resolve(".var/app/com.atlauncher.ATLauncher/data/instances"));
        add(folders, "ATLauncher", home.resolve("AppData/Roaming/ATLauncher/instances"));
        add(folders, "CurseForge", home.resolve("curseforge/minecraft/Instances"));
        add(folders, "CurseForge", home.resolve("Documents/curseforge/minecraft/Instances"));
        return folders;
    }

    private static void add(Map<String, List<Path>> folders, String launcher, Path folder) {
        List<Path> known = folders.computeIfAbsent(launcher, name -> new ArrayList<>());
        // Windows doesn't care about upper and lower case, so two spellings can be the same folder
        if (known.stream().noneMatch(other -> other.toString().equalsIgnoreCase(folder.toString()))) {
            known.add(folder);
        }
    }
}
