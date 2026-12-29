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
package com.atlauncher.skins;

import java.io.DataInputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.attribute.BasicFileAttributes;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import com.atlauncher.FileSystem;
import com.atlauncher.utils.OS;

/**
 * The skins of players the user met. Minecraft keeps every skin it loaded in a folder beside its sounds, so they are
 * already on this computer and nobody has to be asked. The files are called by a checksum, so whose they are is only
 * known to the user.
 */
public final class SeenSkins {
    /**
     * Older ones are left out, a list of thousands is no help
     */
    private static final int MAX = 1000;

    public static final class Seen {
        public final Path file;
        public final long time;

        Seen(Path file, long time) {
            this.file = file;
            this.time = time;
        }
    }

    private SeenSkins() {}

    /**
     * @return the newest first
     */
    public static List<Seen> find() {
        Path home = Paths.get(System.getProperty("user.home"));
        List<Path> folders = new ArrayList<>();
        folders.add(FileSystem.ASSETS.resolve("skins"));
        if (OS.isWindows()) {
            folders.add(home.resolve("AppData/Roaming/.minecraft/assets/skins"));
            folders.add(home.resolve("AppData/Roaming/PrismLauncher/assets/skins"));
        } else if (OS.isMac()) {
            folders.add(home.resolve("Library/Application Support/minecraft/assets/skins"));
            folders.add(home.resolve("Library/Application Support/PrismLauncher/assets/skins"));
        } else {
            folders.add(home.resolve(".minecraft/assets/skins"));
            folders.add(home.resolve(".local/share/PrismLauncher/assets/skins"));
            folders.add(home.resolve(".local/share/atlauncher/assets/skins"));
            folders.add(home.resolve(".var/app/org.prismlauncher.PrismLauncher/data/PrismLauncher/assets/skins"));
            folders.add(home.resolve(".var/app/com.atlauncher.ATLauncher/data/assets/skins"));
        }
        return find(folders);
    }

    static List<Seen> find(List<Path> folders) {
        List<Seen> found = new ArrayList<>();
        for (Path folder : folders) {
            // two letters, then the files that start with them
            try (Stream<Path> files = Files.walk(folder, 2)) {
                files.forEach(file -> {
                    try {
                        BasicFileAttributes attributes = Files.readAttributes(file, BasicFileAttributes.class);
                        if (attributes.isRegularFile() && attributes.size() <= SkinImage.MAX_BYTES) {
                            found.add(new Seen(file, attributes.lastModifiedTime().toMillis()));
                        }
                    } catch (IOException e) {
                        // deleted by the game meanwhile
                    }
                });
            } catch (IOException | UncheckedIOException e) {
                // this launcher isn't there
            }
        }
        found.sort((a, b) -> Long.compare(b.time, a.time));
        Set<String> names = new HashSet<>();
        found.removeIf(seen -> !names.add(seen.file.getFileName().toString()));
        return found.stream().filter(seen -> isSkin(seen.file)).limit(MAX).collect(Collectors.toList());
    }

    /**
     * Capes are in the same folder. They are twice as wide as high, like skins from before Minecraft 1.8, which are
     * left out with them.
     */
    static boolean isSkin(Path file) {
        try (DataInputStream in = new DataInputStream(Files.newInputStream(file))) {
            // a PNG starts with 8 bytes that are always the same, then 8 about the header, then the size
            if (in.readLong() != 0x89504E470D0A1A0AL) {
                return false;
            }
            in.readLong();
            int width = in.readInt();
            return width >= 64 && width == in.readInt();
        } catch (IOException e) {
            return false;
        }
    }
}
