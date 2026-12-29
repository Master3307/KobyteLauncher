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
package com.atlauncher.data.multimc;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import com.atlauncher.utils.FileProgress;
import com.atlauncher.utils.Utils;

public class MultiMCManifest {
    public List<MultiMCComponent> components = new ArrayList<>();
    public int formatVersion;

    public transient MultiMCInstanceConfig config;

    /**
     * Set if the files of the game are elsewhere, like in the folder of another launcher
     */
    public transient Path gameFolder;
    /**
     * Set if another launcher keeps its own files in the folder of the game
     */
    public transient boolean isShared;
    private static final List<String> FOLDERS_OF_LAUNCHERS = Arrays.asList("assets", "libraries", "versions", "runtime",
        "launcher", "webcache", "webcache2", "bin", "staging", "update_files", "quickplay", "natives", "logs",
        "crash-reports");
    private static final Pattern FILES_OF_GAME = Pattern
        .compile("(options.*|servers|command_history|hotbar)\\.(txt|dat|nbt)");

    /**
     * Copies the files of the game. Those of the launcher stay where they are, because some of them are for signing in.
     */
    public void copyGame(Path extractedPath, Path target) throws IOException {
        Path game = getGameFolder(extractedPath);
        if (!isShared) {
            Utils.copyDirectory(game.toFile(), target.toFile());
            return;
        }
        List<Path> files;
        try (Stream<Path> all = Files.list(game)) {
            files = all.filter(MultiMCManifest::isOfGame).collect(Collectors.toList());
        }
        try (FileProgress progress = FileProgress.start(FileProgress.Action.COPYING,
            () -> files.stream().mapToLong(FileProgress::getSize).sum())) {
            for (Path file : files) {
                if (Files.isDirectory(file)) {
                    Utils.copyDirectory(file.toFile(), target.toFile(), true);
                } else {
                    Files.copy(file, target.resolve(file.getFileName()), StandardCopyOption.REPLACE_EXISTING);
                }
            }
        }
    }

    private static boolean isOfGame(Path file) {
        String name = file.getFileName().toString().toLowerCase(Locale.ENGLISH);
        return Files.isDirectory(file)
            ? !FOLDERS_OF_LAUNCHERS.contains(name) && !name.contains("natives") && !name.startsWith(".")
            : FILES_OF_GAME.matcher(name).matches();
    }

    public Path getGameFolder(Path extractedPath) {
        if (gameFolder != null) {
            return gameFolder;
        }
        Path hidden = extractedPath.resolve(".minecraft");
        return Files.exists(hidden) ? hidden : extractedPath.resolve("minecraft");
    }

    public List<MultiMCComponent> getNonStandardComponents() {
        return components.stream().filter(
            c -> (c.disabled == null || !c.disabled) && !c.uid.equalsIgnoreCase(
                "net.minecraft") && !c.uid.equalsIgnoreCase(
                "org.quiltmc.quilt-loader") && !c.uid.equalsIgnoreCase(
                "net.fabricmc.fabric-loader") && !c.uid.equalsIgnoreCase(
                "net.neoforged") && !c.uid.equalsIgnoreCase(
                "net.minecraftforge") && !c.uid.equalsIgnoreCase(
                "com.mumfrey.liteloader") && !c.uid.equalsIgnoreCase(
                "net.fabricmc.intermediary") && !c.uid.equalsIgnoreCase(
                "org.lwjgl3")).collect(Collectors.toList());
    }
}
