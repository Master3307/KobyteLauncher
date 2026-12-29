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
package com.atlauncher.compat;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.when;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.mockito.MockedStatic;

import com.atlauncher.App;
import com.atlauncher.FileSystem;
import com.atlauncher.data.DisableableMod;
import com.atlauncher.data.ModManagement;
import com.atlauncher.data.Settings;
import com.atlauncher.data.Type;
import com.atlauncher.data.minecraft.loaders.LoaderVersion;
import com.atlauncher.data.modrinth.ModrinthChannel;
import com.atlauncher.data.modrinth.ModrinthDependency;
import com.atlauncher.data.modrinth.ModrinthDependencyType;
import com.atlauncher.data.modrinth.ModrinthFile;
import com.atlauncher.data.modrinth.ModrinthProject;
import com.atlauncher.data.modrinth.ModrinthVersion;
import com.atlauncher.utils.Hashing;
import com.atlauncher.utils.ModrinthApi;

/** Looks for updates of made-up mods. Their files are put where downloads are kept, so nothing is downloaded. */
public class ModUpdatesTest {
    private static final LoaderVersion FABRIC = new LoaderVersion("0.19", false, "Fabric");
    private static final String PREFIX = "kobyte-test-";

    @TempDir
    Path folder;

    private final ModManagement instance = mock(ModManagement.class);
    private final Map<String, String> hashes = new HashMap<>();
    private final Map<String, List<ModrinthVersion>> versions = new HashMap<>();
    private final List<Path> downloads = new ArrayList<>();

    private Settings settings;

    @BeforeEach
    public void setUp() throws IOException {
        settings = App.settings;
        App.settings = new Settings();
        when(instance.getRoot()).thenReturn(folder);
        when(instance.getMinecraftVersion()).thenReturn("1.21");
        when(instance.getLoaderVersion()).thenReturn(FABRIC);
        Files.createDirectories(folder.resolve("mods"));
        Files.createDirectories(FileSystem.DOWNLOADS);
    }

    @AfterEach
    public void tearDown() throws IOException {
        App.settings = settings;
        for (Path download : downloads) {
            Files.deleteIfExists(download);
        }
    }

    private static Path jar(Path file, String id, String version, String depends) throws IOException {
        try (ZipOutputStream zip = new ZipOutputStream(Files.newOutputStream(file))) {
            zip.putNextEntry(new ZipEntry("fabric.mod.json"));
            zip.write(("{\"id\":\"" + id + "\",\"version\":\"" + version + "\",\"depends\":{" + depends + "}}")
                .getBytes());
        }
        return file;
    }

    /**
     * @param day of the month it came out
     */
    private ModrinthVersion version(String id, String number, int day, String depends, ModrinthChannel channel)
        throws IOException {
        Path file = jar(FileSystem.DOWNLOADS.resolve(PREFIX + id + "-" + number + ".jar"), id, number, depends);
        downloads.add(file);

        ModrinthVersion version = new ModrinthVersion();
        // what was read is kept by this ID, so every test needs its own
        version.id = id + number + System.nanoTime();
        version.projectId = id;
        version.versionNumber = number;
        version.versionType = channel;
        version.datePublished = String.format("2026-01-%02dT10:00:00.123456Z", day);
        ModrinthFile primary = new ModrinthFile();
        primary.primary = true;
        primary.filename = file.getFileName().toString();
        primary.url = "https://example.invalid/" + primary.filename;
        primary.hashes = Collections.singletonMap("sha512", Hashing.sha512(file).toString());
        version.files = Collections.singletonList(primary);
        versions.computeIfAbsent(id, key -> new ArrayList<>()).add(version);
        return version;
    }

    private DisableableMod installed(ModrinthVersion version, String depends) throws IOException {
        DisableableMod mod = new DisableableMod();
        mod.file = version.projectId + ".jar";
        mod.type = Type.mods;
        mod.modrinthVersion = version;
        mod.modrinthProject = project(version.projectId);
        Path file = jar(folder.resolve("mods").resolve(mod.file), version.projectId, version.versionNumber, depends);
        hashes.put(Hashing.sha1(file).toString(), version.projectId);
        return mod;
    }

    private static ModrinthProject project(String id) {
        ModrinthProject project = new ModrinthProject();
        project.id = id;
        project.title = id;
        return project;
    }

    private ModUpdates find(DisableableMod... mods) {
        // Modrinth's newest one, which can be a beta
        Map<String, ModrinthVersion> latest = new HashMap<>();
        hashes.forEach((hash, id) -> latest.put(hash, versions.get(id).get(versions.get(id).size() - 1)));
        try (MockedStatic<ModrinthApi> api = mockStatic(ModrinthApi.class)) {
            api.when(() -> ModrinthApi.getLatestVersions(any(), eq("1.21"), eq(FABRIC))).thenReturn(latest);
            api.when(() -> ModrinthApi.getVersions(any(), eq("1.21"), eq(FABRIC), eq(false)))
                .thenAnswer(call -> versions.get(call.<String>getArgument(0)));
            api.when(() -> ModrinthApi.getProject(any())).thenAnswer(call -> project(call.getArgument(0)));
            return ModUpdates.find(instance, Arrays.asList(mods));
        }
    }

    @Test
    public void testFindsVersionsThatFitAndSaysWhyNotTheNewest() throws IOException {
        DisableableMod sodium = installed(version("sodium", "0.5", 1, "", ModrinthChannel.RELEASE), "");
        version("sodium", "0.6", 2, "", ModrinthChannel.RELEASE);
        version("sodium", "0.7", 3, "", ModrinthChannel.RELEASE);
        version("sodium", "0.8", 4, "", ModrinthChannel.BETA);
        DisableableMod iris = installed(version("iris", "1", 1, "", ModrinthChannel.RELEASE),
            "\"sodium\":\"0.5.x\"");
        version("iris", "2", 2, "\"sodium\":\"0.6.x\"", ModrinthChannel.RELEASE);

        List<ModUpdates.Update> updates = find(sodium, iris).getUpdates();
        assertEquals("iris", updates.get(0).name);
        assertEquals("2", updates.get(0).getVersion().versionNumber);
        assertEquals("0.6", updates.get(1).getVersion().versionNumber);
        assertEquals("0.7", updates.get(1).getNewest().versionNumber);
        assertEquals("iris needs sodium 0.6.x", ModUpdates.describe(updates.get(1).heldBackBy));
    }

    @Test
    public void testAddsANewModThatAnUpdateNeeds() throws IOException {
        DisableableMod mod = installed(version("mod", "1", 1, "", ModrinthChannel.RELEASE), "");
        ModrinthDependency dependency = new ModrinthDependency();
        dependency.projectId = "library";
        dependency.dependencyType = ModrinthDependencyType.REQUIRED;
        version("mod", "2", 2, "\"library\":\"*\"", ModrinthChannel.RELEASE).dependencies = Collections
            .singletonList(dependency);
        version("library", "5", 1, "", ModrinthChannel.RELEASE);

        List<ModUpdates.Update> updates = find(mod).getUpdates();
        assertEquals("library", updates.get(0).name);
        assertNull(updates.get(0).installedVersion);
        assertEquals("2", updates.get(1).getVersion().versionNumber);
    }

    @Test
    public void testLeavesAModWhoseUpdateNeedsANewerLoader() throws IOException {
        DisableableMod mod = installed(version("mod", "1", 1, "", ModrinthChannel.RELEASE), "");
        version("mod", "2", 2, "\"fabricloader\":\">=0.20\"", ModrinthChannel.RELEASE);

        ModUpdates.Update update = find(mod).getUpdates().get(0);
        assertNull(update.getVersion());
        assertTrue(ModUpdates.describe(update.heldBackBy).startsWith("mod needs Fabric"));
    }
}
