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
import static org.junit.jupiter.api.Assertions.assertNull;

import java.io.DataOutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.zip.GZIPOutputStream;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

public class LevelDatTest {
    @Test
    public void testReadsTheVersion(@TempDir Path world) throws Exception {
        try (DataOutputStream out = new DataOutputStream(
            new GZIPOutputStream(Files.newOutputStream(world.resolve("level.dat"))))) {
            start(out, 10, "");
            start(out, 10, "Data");
            start(out, 3, "DataVersion");
            out.writeInt(4189);
            start(out, 10, "Version");
            start(out, 8, "Name");
            out.writeUTF("1.21.4");
            out.write(new byte[3]);
        }

        assertEquals("1.21.4", LevelDat.getVersion(world));
    }

    @Test
    public void testBrokenOrMissingFilesHaveNone(@TempDir Path world) throws Exception {
        assertNull(LevelDat.getVersion(world));
        Files.write(world.resolve("level.dat"), new byte[] { 1, 2, 3 });
        assertNull(LevelDat.getVersion(world));
    }

    private static void start(DataOutputStream out, int type, String name) throws Exception {
        out.writeByte(type);
        out.writeUTF(name);
    }
}
