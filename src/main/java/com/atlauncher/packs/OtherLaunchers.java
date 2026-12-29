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
package com.atlauncher.packs;

import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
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
            List<FoundPack> packs = readAll(folders);
            if (!packs.isEmpty()) {
                found.put(name, packs);
            }
        });
        List<FoundPack> minecraft = new ArrayList<>();
        for (Path folder : getMinecraftFolders()) {
            minecraft.addAll(FoundPack.readMinecraft(folder));
        }
        if (!minecraft.isEmpty()) {
            found.put("Minecraft Launcher", minecraft);
        }
        return found;
    }

    /**
     * @return only the instances of ATLauncher. Not for the event thread either.
     */
    static List<FoundPack> findATLauncher() {
        List<FoundPack> packs = new ArrayList<>();
        getFolders().forEach((name, folders) -> {
            if (name.startsWith("ATLauncher")) {
                packs.addAll(readAll(folders));
            }
        });
        return packs;
    }

    /**
     * @return the folders ATLauncher may have its files in, no matter if they exist
     */
    static List<Path> getATLauncherFolders() {
        List<Path> bases = new ArrayList<>();
        getFolders().forEach((name, folders) -> {
            if (name.startsWith("ATLauncher")) {
                folders.forEach(folder -> bases.add(folder.getParent()));
            }
        });
        return bases;
    }

    private static List<FoundPack> readAll(List<Path> folders) {
        List<FoundPack> packs = new ArrayList<>();
        for (Path folder : folders) {
            if (Files.isDirectory(folder) && !folder.equals(FileSystem.INSTANCES)) {
                packs.addAll(FoundPack.readAll(folder));
            }
        }
        return packs;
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
            data.add(home.resolve(".config"));
            for (String id : new String[] { "org.prismlauncher.PrismLauncher", "com.atlauncher.ATLauncher",
                "com.modrinth.ModrinthApp", "io.gdevs.GDLauncher", "org.polymc.PolyMC",
                "org.fn2006.PollyMC" }) {
                data.add(home.resolve(".var/app").resolve(id).resolve("data"));
            }
        }

        Map<String, List<Path>> folders = new LinkedHashMap<>();
        for (Path folder : data) {
            add(folders, "Prism Launcher", folder.resolve("PrismLauncher/instances"));
            add(folders, "MultiMC", folder.resolve("multimc/instances"));
            add(folders, "PolyMC", folder.resolve("PolyMC/instances"));
            add(folders, "PollyMC", folder.resolve("PollyMC/instances"));
            add(folders, "ElyPrism", folder.resolve("ElyPrismLauncher/instances"));
            add(folders, "Freesm Launcher", folder.resolve("FreesmLauncher/instances"));
            add(folders, "ATLauncher", folder.resolve("atlauncher/instances"));
            add(folders, "Modrinth App", folder.resolve("ModrinthApp/profiles"));
            add(folders, "Modrinth App", folder.resolve("com.modrinth.theseus/profiles"));
            add(folders, "GDLauncher", folder.resolve("gdlauncher_carbon/data/instances"));
            add(folders, "GDLauncher", folder.resolve("gdlauncher_next/instances"));
            add(folders, "FTB App", folder.resolve(".ftba/instances"));
            add(folders, "Technic", folder.resolve(".technic/modpacks"));
            add(folders, "Technic", folder.resolve("technic/modpacks"));
        }
        // these have their folder directly in the home folder, on some systems at least
        add(folders, "FTB App", home.resolve(".ftba/instances"));
        add(folders, "Technic", home.resolve(".technic/modpacks"));
        add(folders, "X Minecraft Launcher", home.resolve(".minecraftx/instances"));
        // the Flatpak has no folder of its own name in its data
        add(folders, "ATLauncher (Flatpak)", home.resolve(".var/app/com.atlauncher.ATLauncher/data/instances"));
        add(folders, "ATLauncher", home.resolve("AppData/Roaming/ATLauncher/instances"));
        // on macOS it saves everything inside the app
        add(folders, "ATLauncher", Paths.get("/Applications/ATLauncher.app/Contents/Java/instances"));
        add(folders, "CurseForge", home.resolve("curseforge/minecraft/Instances"));
        add(folders, "CurseForge", home.resolve("Documents/curseforge/minecraft/Instances"));
        return folders;
    }

    /**
     * Where Minecraft's own launcher keeps everything. HMCL, SKlauncher and others use the same folder.
     */
    private static List<Path> getMinecraftFolders() {
        Path home = Paths.get(System.getProperty("user.home"));
        if (OS.isWindows()) {
            return Collections.singletonList(System.getenv("APPDATA") == null
                ? home.resolve("AppData/Roaming/.minecraft") : Paths.get(System.getenv("APPDATA"), ".minecraft"));
        } else if (OS.isMac()) {
            return Collections.singletonList(home.resolve("Library/Application Support/minecraft"));
        }
        return Arrays.asList(home.resolve(".minecraft"),
            home.resolve(".var/app/com.mojang.Minecraft/.minecraft"));
    }

    private static void add(Map<String, List<Path>> folders, String launcher, Path folder) {
        List<Path> known = folders.computeIfAbsent(launcher, name -> new ArrayList<>());
        // Windows doesn't care about upper and lower case, so two spellings can be the same folder
        if (known.stream().noneMatch(other -> other.toString().equalsIgnoreCase(folder.toString()))) {
            known.add(folder);
        }
    }
}
