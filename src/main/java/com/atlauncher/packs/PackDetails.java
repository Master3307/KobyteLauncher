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

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;

import com.atlauncher.Gsons;
import com.atlauncher.data.Instance;
import com.atlauncher.managers.LogManager;
import com.atlauncher.skins.SkinFile;
import com.google.gson.JsonParseException;

/**
 * What our packs know besides Modrinth's format. A Kobyte pack is a normal .mrpack, which every launcher that knows
 * them can open, with two more files: kobyte.json, this class, and icon.png, the picture. Turned off mods are in
 * overrides/disabledmods, where other launchers copy them to but the game doesn't look.
 * <p>
 * Commands, the path of Java and its arguments are left out on purpose, and nothing here should ever read them: a pack
 * from someone else could otherwise run anything on this computer.
 */
public class PackDetails {
    public static final String FILE = "kobyte.json";
    public static final String PICTURE = "icon.png";
    public static final String DISABLED_MODS = "disabledmods";
    private static final int MAX_BYTES = 1024 * 1024;
    /**
     * Less or more than this is a mistake, or meant to stop the computer
     */
    private static final int MIN_MEMORY = 512;
    private static final int MAX_MEMORY = 32768;

    public int formatVersion = 1;
    public String author;
    public String description;
    /**
     * In MB, null if the instance has no setting of its own
     */
    public Integer memory;

    /**
     * Adds the two files and the turned off mods to a pack that is about to be zipped
     */
    public static void write(Instance instance, String author, Path folder) throws IOException {
        PackDetails details = new PackDetails();
        details.author = author;
        details.description = instance.launcher.description;
        details.memory = instance.launcher.maximumMemory;
        Files.write(folder.resolve(FILE), Gsons.DEFAULT.toJson(details).getBytes(StandardCharsets.UTF_8));

        if (instance.hasCustomImage()) {
            Files.copy(instance.getRoot().resolve("instance.png"), folder.resolve(PICTURE));
        }

        Path disabled = instance.getRoot().resolve(DISABLED_MODS);
        if (Files.isDirectory(disabled)) {
            Path target = Files.createDirectories(folder.resolve("overrides").resolve(DISABLED_MODS));
            try (DirectoryStream<Path> mods = Files.newDirectoryStream(disabled, "*.{jar,zip}")) {
                for (Path mod : mods) {
                    Files.copy(mod, target.resolve(mod.getFileName()), StandardCopyOption.REPLACE_EXISTING);
                }
            }
        }
    }

    /**
     * Gives an instance what its pack says about it. A pack without the files changes nothing. After an update, the
     * user's own picture and memory stay.
     */
    public static void apply(Path folder, Instance instance) {
        try {
            if (Files.exists(folder.resolve(PICTURE)) && !Files.exists(instance.getRoot().resolve("instance.png"))) {
                Files.copy(folder.resolve(PICTURE), instance.getRoot().resolve("instance.png"));
            }
            if (!Files.exists(folder.resolve(FILE))) {
                return;
            }
            byte[] file = SkinFile.readLimited(Files.newInputStream(folder.resolve(FILE)), MAX_BYTES);
            PackDetails details = file == null ? null
                : Gsons.DEFAULT.fromJson(new String(file, StandardCharsets.UTF_8), PackDetails.class);
            if (details == null) {
                return;
            }
            if (details.description != null) {
                instance.launcher.description = details.description;
            }
            if (instance.launcher.maximumMemory == null && details.memory != null && details.memory >= MIN_MEMORY && details.memory <= MAX_MEMORY) {
                instance.launcher.maximumMemory = details.memory;
            }
        } catch (IOException | JsonParseException e) {
            // the pack itself is complete without them
            LogManager.logStackTrace("Couldn't read the details of the pack", e);
        }
    }
}
