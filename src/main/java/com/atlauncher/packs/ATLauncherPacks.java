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

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;

import com.atlauncher.managers.LogManager;
import com.atlauncher.utils.Java;
import com.atlauncher.utils.MicrosoftAuthAPI;
import com.atlauncher.utils.OS;
import com.atlauncher.utils.Utils;

/**
 * Lets people play before Mojang allows our own sign-in: shows the instances of an installed ATLauncher, and has
 * ATLauncher start them, which signs in by itself. Its accounts are never read, because they belong to its Microsoft ID,
 * which forks must not use. Nothing in its folder is changed either. All of this is gone as soon as we can sign in.
 */
public final class ATLauncherPacks {
    private static final String FLATPAK = "com.atlauncher.ATLauncher";

    private ATLauncherPacks() {}

    /**
     * Reads a few files of every instance, so not for the event thread
     *
     * @return the instances that ATLauncher can start, none when we can sign in ourselves
     */
    public static List<FoundPack> find() {
        // out of our own Flatpak, no other program can be started
        if (MicrosoftAuthAPI.canSignIn() || OS.isUsingFlatpak()) {
            return Collections.emptyList();
        }
        return OtherLaunchers.findATLauncher().stream().filter(pack -> getCommand(pack) != null)
            .collect(Collectors.toList());
    }

    public static void play(FoundPack pack) throws IOException {
        List<String> command = getCommand(pack);
        if (command == null) {
            throw new IOException("ATLauncher is gone");
        }
        LogManager.info("Starting " + pack.name + " with ATLauncher");
        File nowhere = new File(OS.isWindows() ? "NUL" : "/dev/null");
        // without the redirects, it would stop as soon as nobody reads what it writes
        new ProcessBuilder(command).directory(getBase(pack).toFile()).redirectErrorStream(true)
            .redirectOutput(nowhere).start();
    }

    /**
     * @return what starts the instance, or null if the program isn't where it belongs
     */
    static List<String> getCommand(FoundPack pack) {
        Path base = getBase(pack);
        Path app = base.resolve("../..").normalize();
        List<String> command = new ArrayList<>();
        if (base.endsWith(Paths.get(FLATPAK, "data"))) {
            command.addAll(Arrays.asList("flatpak", "run", FLATPAK));
        } else if (OS.isWindows() && Files.exists(base.resolve("ATLauncher.exe"))) {
            command.add(base.resolve("ATLauncher.exe").toString());
        } else if (app.endsWith("ATLauncher.app")) {
            // -n, because an ATLauncher that is already open wouldn't get the name
            command.addAll(Arrays.asList("open", "-n", "-a", app.toString(), "--args"));
        } else if (base.equals(Paths.get(System.getProperty("user.home"), ".local/share/atlauncher"))
            && Utils.executableInPath("atlauncher")) {
            command.add("atlauncher");
        } else if (Files.exists(base.resolve("ATLauncher.jar"))) {
            command.addAll(Arrays.asList(Java.getPathToSystemJavaExecutable(), "-jar",
                base.resolve("ATLauncher.jar").toString()));
        } else {
            return null;
        }
        command.add("--launch=" + pack.name);
        return command;
    }

    /**
     * @return ATLauncher's own folder, which has the folder "instances"
     */
    private static Path getBase(FoundPack pack) {
        return pack.folder.toAbsolutePath().getParent().getParent();
    }
}
