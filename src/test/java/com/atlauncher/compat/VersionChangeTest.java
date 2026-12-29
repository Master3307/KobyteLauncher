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
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.function.Supplier;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import com.atlauncher.Gsons;
import com.atlauncher.data.DisableableMod;
import com.atlauncher.data.Instance;
import com.atlauncher.data.InstanceLauncher;
import com.atlauncher.data.modrinth.ModrinthProject;

public class VersionChangeTest {
    @Test
    public void testNamesTheCopyAfterItsVersion() {
        assertEquals("My Pack 1.21.4", VersionChange.getNewName("My Pack 1.20.1", "1.20.1", "1.21.4"));
        assertEquals("My Pack 1.21.4", VersionChange.getNewName("My Pack", "1.20.1", "1.21.4"));
    }

    @Test
    public void testFindsPortsByTheirName() {
        assertEquals("entityculling", VersionChange.simplify("Entity Culling (Fabric/Forge)"));
        assertEquals("entityculling", VersionChange.simplify("[Unofficial] EntityCulling"));
    }

    @Test
    public void testChosenPacksStayChosen(@TempDir Path root) throws Exception {
        Path options = root.resolve("options.txt");
        Files.write(options, "resourcePacks:[\"vanilla\",\"file/Old 1.0.zip\"]\nfov:0.5\n".getBytes(StandardCharsets.UTF_8));

        VersionChange.renameInOptions(root, "Old 1.0.zip", "New 2.0.zip");

        assertEquals("resourcePacks:[\"vanilla\",\"file/New 2.0.zip\"]\nfov:0.5\n",
            new String(Files.readAllBytes(options), StandardCharsets.UTF_8));
    }

    @Test
    public void testKnowsBigSteps() {
        assertTrue(VersionChange.isSmallStep("1.21.10", "1.21.11"));
        assertTrue(VersionChange.isSmallStep("26.1", "26.1.2"));
        assertFalse(VersionChange.isSmallStep("1.20.1", "1.21.1"));
        assertFalse(VersionChange.isSmallStep("1.2", "1.21"));
    }

    @Test
    public void testFindsProjectsOnlyByTheirWholeName() {
        JarMod mod = new JarMod("farmers_delight", "1", "Farmer's Delight (Forge)", false);
        assertEquals(Arrays.asList("farmers_delight", "farmers-delight"), VersionChange.getSlugs(mod));

        ModrinthProject project = new ModrinthProject();
        project.title = "Farmer's Delight";
        project.downloads = 1_000_000;
        assertTrue(VersionChange.isSame(mod, project));
        project.downloads = 12;
        assertFalse(VersionChange.isSame(mod, project));
        project.downloads = 1_000_000;
        project.title = "Farmer's Delight Extra";
        assertFalse(VersionChange.isSame(mod, project));
    }

    @Test
    public void testAnotherModInTheFileDoesNotCount() {
        List<JarMod> installed = Collections.singletonList(new JarMod("create", "1", "Create", false));
        List<JarMod> same = Arrays.asList(new JarMod("flywheel", "1", "Flywheel", true),
            new JarMod("create", "2", "Create", false));
        List<JarMod> other = Arrays.asList(new JarMod("evil", "2", "Create", false),
            new JarMod("create", "2", "Create", true));

        List<Supplier<List<JarMod>>> files = ModUpdates.onlySameMod(installed,
            Arrays.asList(() -> same, () -> other, () -> null));

        assertEquals(same, files.get(0).get());
        assertNull(files.get(1).get());
        assertNull(files.get(2).get());
    }

    @Test
    public void testDetachesFromTheModpack() {
        Instance instance = Gsons.DEFAULT.fromJson("{}", Instance.class);
        instance.launcher = new InstanceLauncher();
        instance.launcher.modrinthProject = new ModrinthProject();
        instance.launcher.javaPath = "/java8";
        DisableableMod mod = new DisableableMod();
        instance.launcher.mods.add(mod);

        VersionChange.detach(instance, "1.20.1");

        assertNull(instance.launcher.modrinthProject);
        assertNull(instance.launcher.javaPath);
        assertEquals("1.20.1", instance.launcher.version);
        assertTrue(mod.userAdded);
    }
}
