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
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.when;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Collections;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.mockito.MockedStatic;

import com.atlauncher.App;
import com.atlauncher.data.DisableableMod;
import com.atlauncher.data.ModManagement;
import com.atlauncher.data.Settings;
import com.atlauncher.data.Type;
import com.atlauncher.data.curseforge.CurseForgeFile;
import com.atlauncher.data.curseforge.CurseForgeFingerprint;
import com.atlauncher.data.curseforge.CurseForgeFingerprintedMod;
import com.atlauncher.data.curseforge.CurseForgeProject;
import com.atlauncher.data.modrinth.ModrinthProject;
import com.atlauncher.data.modrinth.ModrinthVersion;

/** Finds a disabled mod, which is in another folder, on both platforms. */
public class ModPlatformsTest {
    @TempDir
    Path folder;

    private Settings settings;
    private final ModManagement owner = mock(ModManagement.class);
    private final DisableableMod mod = new DisableableMod();

    @BeforeEach
    public void setUp() throws Exception {
        settings = App.settings;
        App.settings = new Settings();
        App.settings.dontCheckModsOnCurseForge = true;
        App.settings.dontCheckModsOnModrinth = true;
        when(owner.getRoot()).thenReturn(folder);
        mod.name = mod.file = "mod.jar";
        mod.type = Type.mods;
        mod.disabled = true;
        Files.createDirectory(folder.resolve("disabledmods"));
        Files.write(folder.resolve("disabledmods/mod.jar"), new byte[] { 1, 2, 3 });
    }

    @AfterEach
    public void tearDown() {
        App.settings = settings;
    }

    @Test
    public void testFindsADisabledModOnModrinth() {
        App.settings.dontCheckModsOnModrinth = false;
        ModrinthVersion version = new ModrinthVersion();
        version.projectId = "id";
        ModrinthProject project = new ModrinthProject();
        project.title = "Real name";
        String hash = Hashing.sha1(folder.resolve("disabledmods/mod.jar")).toString();

        try (MockedStatic<ModrinthApi> api = mockStatic(ModrinthApi.class)) {
            api.when(() -> ModrinthApi.getVersionsFromSha1Hashes(new String[] { hash }))
                .thenReturn(Collections.singletonMap(hash, version));
            api.when(() -> ModrinthApi.getProjectsAsMap(any(String[].class)))
                .thenReturn(Collections.singletonMap("id", project));
            ModPlatforms.identify(Collections.singletonList(mod), owner, false);
        }

        assertSame(project, mod.modrinthProject);
        assertEquals("Real name", mod.name);
    }

    @Test
    public void testOnlyKeepsWhatCurseForgeApproved() throws Exception {
        App.settings.dontCheckModsOnCurseForge = false;
        CurseForgeFingerprintedMod match = new CurseForgeFingerprintedMod();
        match.id = 7;
        match.file = new CurseForgeFile();
        match.file.packageFingerprint = Hashing.murmur(folder.resolve("disabledmods/mod.jar"));
        CurseForgeFingerprint answer = new CurseForgeFingerprint();
        answer.exactMatches = Collections.singletonList(match);
        CurseForgeProject project = new CurseForgeProject();
        project.name = "Real name";

        try (MockedStatic<CurseForgeApi> api = mockStatic(CurseForgeApi.class)) {
            api.when(() -> CurseForgeApi.checkFingerprints(any())).thenReturn(answer);
            api.when(() -> CurseForgeApi.getProjectsAsMap(any()))
                .thenReturn(Collections.singletonMap(7, project));

            project.status = 4;
            ModPlatforms.identify(Collections.singletonList(mod), owner, false);
            assertSame(project, mod.curseForgeProject);
            assertEquals("Real name", mod.name);

            project.status = 5;
            ModPlatforms.identify(Collections.singletonList(mod), owner, true);
            assertNull(mod.curseForgeProject);
        }
    }
}
