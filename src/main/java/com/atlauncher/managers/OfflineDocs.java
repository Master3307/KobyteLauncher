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

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Arrays;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

import com.atlauncher.FileSystem;
import com.atlauncher.utils.Utils;
import com.google.common.hash.Hashing;
import com.google.common.io.ByteStreams;

/**
 * Puts the guides of this version into the folder "docs" beside the instances, so that they can be read without internet.
 * The website's build makes them (website/src/docs/Offline.tsx), and build.gradle packs them into the jar.
 */
public final class OfflineDocs {
    private OfflineDocs() {
    }

    /** Only writes something after an update, or if the page is missing. */
    public static void save() {
        try (InputStream packed = Utils.getResourceInputStream("/assets/docs.zip")) {
            // built without the website, like while working on the launcher
            if (packed != null) {
                save(ByteStreams.toByteArray(packed), FileSystem.DOCS, FileSystem.CACHE.resolve("docs.sha256"));
            }
        } catch (IOException e) {
            LogManager.logStackTrace("The guides couldn't be saved", e);
        }
    }

    static void save(byte[] zip, Path folder, Path saved) throws IOException {
        byte[] hash = Hashing.sha256().hashBytes(zip).toString().getBytes(StandardCharsets.UTF_8);
        if (Files.exists(folder.resolve("index.html")) && Files.exists(saved)
            && Arrays.equals(hash, Files.readAllBytes(saved))) {
            return;
        }
        try (ZipInputStream files = new ZipInputStream(new ByteArrayInputStream(zip))) {
            for (ZipEntry file = files.getNextEntry(); file != null; file = files.getNextEntry()) {
                Path target = folder.resolve(file.getName());
                if (!file.isDirectory()) {
                    Files.createDirectories(target.getParent());
                    Files.copy(files, target, StandardCopyOption.REPLACE_EXISTING);
                }
            }
        }
        Files.createDirectories(saved.getParent());
        Files.write(saved, hash);
    }
}
