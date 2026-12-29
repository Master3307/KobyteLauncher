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

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import com.atlauncher.FileSystem;

public class FileUtilsTest {
    @TempDir
    Path otherLauncher;

    /**
     * Importing once deleted the folder it imported from
     */
    @Test
    public void onlyDeletesWhatWeUnpacked() throws IOException {
        Path world = otherLauncher.resolve("saves/world/level.dat");
        Files.createDirectories(world.getParent());
        Files.write(world, new byte[] { 1 });
        assertFalse(FileUtils.deleteUnpacked(otherLauncher));
        assertFalse(FileUtils.deleteUnpacked(FileSystem.TEMP.resolve("..").resolve("instances")));
        assertFalse(FileUtils.deleteUnpacked(FileSystem.TEMP));
        assertTrue(Files.exists(world));

        Path unpacked = FileSystem.TEMP.resolve("file-utils-test/mods");
        Files.createDirectories(unpacked);
        assertTrue(FileUtils.deleteUnpacked(unpacked.getParent()));
        assertFalse(Files.exists(unpacked.getParent()));
    }
}
