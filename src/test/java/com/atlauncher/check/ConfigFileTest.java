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
package com.atlauncher.check;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * Settings must only be reported as broken if they really are, because the fix resets them
 */
public class ConfigFileTest {
    @TempDir
    Path folder;

    @Test
    public void allowsWhatModsWriteIntoJson() {
        assertFalse(ConfigFile.isBrokenJson("{ // a comment\n \"a\": [1, 2,],\n}"));
        assertFalse(ConfigFile.isBrokenJson("\uFEFF{\"a\": 1}"));
        assertFalse(ConfigFile.isBrokenJson("[]"));
    }

    @Test
    public void findsCutOffJson() {
        assertTrue(ConfigFile.isBrokenJson("{\"a\": {\"b\": 1"));
        assertTrue(ConfigFile.isBrokenJson("{\"a\": \"text"));
        assertTrue(ConfigFile.isBrokenJson("  \n"));
    }

    @Test
    public void allowsWhatModsWriteIntoToml() {
        assertFalse(ConfigFile.isBrokenToml(""));
        assertFalse(ConfigFile.isBrokenToml("#Text with \"quotes\nkey = \"a # b\" # comment\n\n[\"a.b\"]\n\t\"c d\" = 1.5\n"));
        assertFalse(ConfigFile.isBrokenToml("list = [\"a\",\n  \"b\",\n]\n[[table]]\nx = {a = 1, b = [2]}"));
        assertFalse(ConfigFile.isBrokenToml("text = \"\"\"\nno = \" key\n\"\"\"\nb = 'C:\\folder\\'"));
    }

    @Test
    public void findsCutOffToml() {
        assertTrue(ConfigFile.isBrokenToml("a = 1\nb = \"tex"));
        assertTrue(ConfigFile.isBrokenToml("a = 1\n[tab"));
        assertTrue(ConfigFile.isBrokenToml("a = 1\nb ="));
        assertTrue(ConfigFile.isBrokenToml("list = [1,\n 2,\n"));
    }

    @Test
    public void findsFilesOfNothingButZeros() throws IOException {
        Path file = folder.resolve("mod.properties");
        Files.write(file, new byte[40]);
        assertTrue(ConfigFile.isBroken(file));

        Files.write(file, new byte[0]);
        assertFalse(ConfigFile.isBroken(file));

        Path unknown = folder.resolve("data.bin");
        Files.write(unknown, new byte[40]);
        assertFalse(ConfigFile.isBroken(unknown));
    }

    @Test
    public void keepsTheFileThatIsReset() throws IOException {
        Path file = folder.resolve("mod.json");
        Files.write(file, "{".getBytes(StandardCharsets.UTF_8));
        PackCheck.setAside(file);

        assertFalse(Files.exists(file));
        assertEquals("{", new String(Files.readAllBytes(folder.resolve("mod.json.broken")), StandardCharsets.UTF_8));
    }
}
