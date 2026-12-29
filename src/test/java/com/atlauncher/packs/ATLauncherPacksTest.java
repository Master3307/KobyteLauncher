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
package com.atlauncher.packs;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Arrays;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

public class ATLauncherPacksTest {
    @TempDir
    Path folder;

    @Test
    public void testStartsTheProgramThatBelongsToTheInstance() throws IOException {
        assertNull(getCommand(folder), "no ATLauncher there");

        Files.createFile(folder.resolve("ATLauncher.jar"));
        List<String> jar = getCommand(folder);
        assertEquals(Arrays.asList("-jar", folder.resolve("ATLauncher.jar").toString(), "--launch=My \"Pack\" & 1"),
            jar.subList(1, jar.size()));

        assertEquals(Arrays.asList("flatpak", "run", "com.atlauncher.ATLauncher", "--launch=My \"Pack\" & 1"),
            getCommand(folder.resolve(".var/app/com.atlauncher.ATLauncher/data")));

        Path app = Paths.get("/Applications/ATLauncher.app").toAbsolutePath();
        assertEquals(Arrays.asList("open", "-n", "-a", app.toString(), "--args", "--launch=My \"Pack\" & 1"),
            getCommand(app.resolve("Contents/Java")));
    }

    private static List<String> getCommand(Path base) {
        FoundPack pack = new FoundPack();
        pack.folder = base.resolve("instances/MyPack1");
        // ATLauncher looks for the name, not for the folder
        pack.name = "My \"Pack\" & 1";
        return ATLauncherPacks.getCommand(pack);
    }
}
