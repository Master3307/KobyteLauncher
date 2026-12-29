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

import java.io.IOException;
import java.nio.file.DirectoryStream;
import java.nio.file.FileVisitResult;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.SimpleFileVisitor;
import java.nio.file.attribute.BasicFileAttributes;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Stream;

import com.atlauncher.App;
import com.atlauncher.FileSystem;
import com.atlauncher.data.Instance;
import com.atlauncher.data.Server;
import com.atlauncher.managers.InstanceManager;
import com.atlauncher.managers.LogManager;
import com.atlauncher.managers.ServerManager;

/**
 * What the launcher's folders take up on the disk, and what of it nobody needs any more.
 */
public final class Storage {
    private static final String[] UNITS = { "B", "KB", "MB", "GB", "TB" };

    private Storage() {
    }

    /**
     * The size of all files in these folders. Links aren't followed, because what they point to isn't ours. Can take
     * seconds, so not on Swing's thread.
     */
    public static long size(Path... folders) {
        long[] total = { 0 };

        for (Path folder : folders) {
            if (!Files.exists(folder)) {
                continue;
            }

            try {
                Files.walkFileTree(folder, new SimpleFileVisitor<Path>() {
                    @Override
                    public FileVisitResult visitFile(Path file, BasicFileAttributes attributes) {
                        total[0] += attributes.size();
                        return FileVisitResult.CONTINUE;
                    }

                    /**
                     * A file that is deleted or locked meanwhile is only left out
                     */
                    @Override
                    public FileVisitResult visitFileFailed(Path file, IOException e) {
                        return FileVisitResult.CONTINUE;
                    }
                });
            } catch (IOException e) {
                LogManager.logStackTrace("Couldn't get the size of " + folder, e, false);
            }
        }

        return total[0];
    }

    /**
     * @return for example "2.1 GB"
     */
    public static String format(long bytes) {
        double size = bytes;
        int unit = 0;
        while (size >= 1000 && unit < UNITS.length - 1) {
            size /= 1000;
            unit++;
        }

        return String.format(Locale.getDefault(), unit < 2 || size >= 100 ? "%.0f %s" : "%.1f %s", size, UNITS[unit]);
    }

    public static Path getBackupsPath() {
        return App.settings.backupsPath == null ? FileSystem.BACKUPS : Paths.get(App.settings.backupsPath);
    }

    /**
     * Mojang's Java versions that no instance or server uses.
     *
     * @return the folders, or null if an instance couldn't be loaded, because then nobody knows what it needs
     */
    public static List<Path> getUnusedJava() {
        if (!InstanceManager.getUnavailableInstances().isEmpty()) {
            return null;
        }

        Set<String> used = new HashSet<>();
        List<String> chosen = new ArrayList<>();
        chosen.add(App.settings.javaPath);
        for (Instance instance : InstanceManager.getInstances()) {
            chosen.add(instance.launcher.javaPath);
            used.add(Optional.ofNullable(instance.launcher.javaRuntimeOverride)
                .orElse(instance.javaVersion == null ? null : instance.javaVersion.component));
        }
        for (Server server : ServerManager.getServers()) {
            used.add(server.javaVersion == null ? null : server.javaVersion.component);
        }

        return getUnusedJava(FileSystem.MINECRAFT_RUNTIMES, used, chosen);
    }

    /**
     * @param used   the names Mojang gave the Java versions that are needed
     * @param chosen folders of Java that somebody picked by hand, they can be one of Mojang's too
     */
    static List<Path> getUnusedJava(Path runtimes, Set<String> used, Collection<String> chosen) {
        List<Path> unused = new ArrayList<>();
        if (!Files.isDirectory(runtimes)) {
            return unused;
        }

        try (DirectoryStream<Path> folders = Files.newDirectoryStream(runtimes, Files::isDirectory)) {
            for (Path folder : folders) {
                Stream<String> paths = chosen.stream().filter(Objects::nonNull);
                if (!used.contains(folder.getFileName().toString()) && paths.noneMatch(path -> Paths.get(path)
                    .toAbsolutePath().normalize().startsWith(folder.toAbsolutePath().normalize()))) {
                    unused.add(folder);
                }
            }
        } catch (IOException e) {
            LogManager.logStackTrace("Couldn't list the installed Java versions", e);
        }

        return unused;
    }
}
