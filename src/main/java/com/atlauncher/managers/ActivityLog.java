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
package com.atlauncher.managers;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Arrays;
import java.util.Collection;
import java.util.Locale;
import java.util.stream.Collectors;

import com.atlauncher.FileSystem;

/**
 * Writes down what the launcher did, in one file per topic in the folder "logs/activity". The console's log starts
 * again with every start of the launcher, these stay, so that people can look up what happened last week.
 *
 * Nothing here is ever sent. Don't write tokens, or names of accounts.
 */
public enum ActivityLog {
    SCANNER,
    MOD_UPDATES,
    VERSION_CHANGES,
    MODS,
    PACK_CHECKS,
    GAMES,
    BACKUPS,
    CLEAN_UP;

    public static final Path FOLDER = FileSystem.LOGS.resolve("activity");
    /**
     * Then the file is moved to the old logs, which the Log Clearer deletes
     */
    private static final long MAX_BYTES = 1_000_000;
    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    public void write(String title, String... details) {
        write(title, Arrays.asList(details));
    }

    /**
     * Never fails, because a full disk must not stop what is being logged
     */
    public synchronized void write(String title, Collection<String> details) {
        Path file = getFile();
        String text = details.stream().map(detail -> "    " + oneLine(detail) + "\n")
            .collect(Collectors.joining("", LocalDateTime.now(ZoneId.systemDefault()).format(TIME) + "  " + oneLine(title) + "\n", ""));

        try {
            Files.createDirectories(FOLDER);
            if (Files.exists(file) && Files.size(file) > MAX_BYTES) {
                Path old = FileSystem.LOGS.resolve("old");
                Files.createDirectories(old);
                Files.move(file, old.resolve(System.currentTimeMillis() + "-" + file.getFileName()),
                    StandardCopyOption.REPLACE_EXISTING);
            }
            Files.write(file, text.getBytes(StandardCharsets.UTF_8), StandardOpenOption.CREATE,
                StandardOpenOption.APPEND);
        } catch (IOException e) {
            LogManager.logStackTrace("Couldn't write to " + file, e, false);
        }
    }

    public Path getFile() {
        return FOLDER.resolve(name().toLowerCase(Locale.ROOT).replace('_', '-') + ".log");
    }

    /**
     * Names of files and mods come from others, and must not look like lines of their own
     */
    private static String oneLine(String text) {
        return text.replaceAll("\\p{Cntrl}+", " ");
    }
}
