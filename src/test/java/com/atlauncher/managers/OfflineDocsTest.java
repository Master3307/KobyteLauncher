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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** The guides are in the folder after the first start, new after an update, and otherwise left alone. */
public class OfflineDocsTest {
    @TempDir
    Path folder;

    @Test
    public void savesTheGuidesOfEachVersionOnce() throws IOException {
        Path page = folder.resolve("docs/index.html");
        save("one");
        assertEquals("one", read(page));
        assertTrue(Files.exists(folder.resolve("docs/pictures/a.webp")));

        Files.write(page, "changed".getBytes(StandardCharsets.UTF_8));
        save("one");
        assertEquals("changed", read(page));
        save("two");
        assertEquals("two", read(page));
        Files.delete(page);
        save("two");
        assertEquals("two", read(page));
    }

    private void save(String text) throws IOException {
        ByteArrayOutputStream zip = new ByteArrayOutputStream();
        try (ZipOutputStream files = new ZipOutputStream(zip)) {
            for (String name : new String[] { "index.html", "pictures/a.webp" }) {
                files.putNextEntry(new ZipEntry(name));
                files.write(text.getBytes(StandardCharsets.UTF_8));
            }
        }
        OfflineDocs.save(zip.toByteArray(), folder.resolve("docs"), folder.resolve("cache/docs.sha256"));
    }

    private static String read(Path file) throws IOException {
        return new String(Files.readAllBytes(file), StandardCharsets.UTF_8);
    }
}
