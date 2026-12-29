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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.Collections;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

public class StorageTest {
    @TempDir
    Path folder;

    @Test
    public void testAddsUpFolders() throws IOException {
        Files.write(Files.createDirectories(folder.resolve("a/b")).resolve("file"), new byte[1500]);
        Files.write(folder.resolve("file"), new byte[500]);
        assertEquals(2000, Storage.size(folder.resolve("a"), folder.resolve("file"), folder.resolve("missing")));
        assertEquals("2 KB", Storage.format(2000));
        assertTrue(Storage.format(2_100_000_000L).matches("2[.,]1 GB"));
    }

    @Test
    public void testFindsOnlyJavaThatNobodyUses() throws IOException {
        for (String name : new String[] { "used", "chosen", "old" }) {
            Files.createDirectories(folder.resolve(name).resolve("linux"));
        }
        assertEquals(Collections.singletonList(folder.resolve("old")), Storage.getUnusedJava(folder,
            Collections.singleton("used"), Arrays.asList(null, folder.resolve("chosen/linux").toString())));
    }
}
