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

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.io.InterruptedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Collectors;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import com.atlauncher.data.Settings;
import com.atlauncher.packs.ATLauncherImport.Item;
import com.atlauncher.packs.ATLauncherImport.Kind;

public class ATLauncherImportTest {
    @TempDir
    Path folder;

    private Path write(String name, String text) throws IOException {
        Path file = folder.resolve(name);
        Files.createDirectories(file.getParent());
        return Files.write(file, text.getBytes(StandardCharsets.UTF_8));
    }

    @Test
    public void testListsWhatIsThereAndNeverAccounts() throws IOException {
        assertFalse(ATLauncherImport.isATLauncher(folder));
        write("configs/ATLauncher.json", "{\"theme\": \"x\"}");
        write("configs/accounts.json", "[]");
        write("instances/Pack/instance.json",
            "{\"id\": \"1.21.4\", \"launcher\": {\"name\": \"My Pack\", \"loaderVersion\": {\"type\": \"Fabric\", \"version\": \"0.16.9\"}}}");
        write("servers/Server/server.json", "{\"name\": \"My Server\"}");
        write("servers/Broken/server.json", "{");
        write("backups/one.zip", "1");
        assertTrue(ATLauncherImport.isATLauncher(folder));

        List<Item> items = ATLauncherImport.read(folder);
        assertEquals("LOOK MODS GAME NETWORK INSTANCE SERVER BACKUPS",
            items.stream().map(item -> item.kind.name()).collect(Collectors.joining(" ")));
        assertEquals("My Pack", items.get(4).name);
        assertEquals("My Server", items.get(5).name);

        write("configs/ATLauncher.json", "{\"wrapperCommand\": \"nice\"}");
        assertTrue(ATLauncherImport.read(folder).stream().anyMatch(item -> item.kind == Kind.COMMANDS));
    }

    @Test
    public void testAllSettingsExist() throws ReflectiveOperationException {
        for (Kind kind : Kind.values()) {
            for (String field : kind.getFields()) {
                Settings.class.getField(field);
                // ours only, and never from somewhere else
                assertFalse(field.equals("blockMalware") || field.equals("enableErrorReporting"));
            }
        }
    }

    @Test
    public void testCopiesEverythingAndLeavesTheOriginal() throws IOException {
        write("from/instance.json", "last");
        write("from/saves/World/level.dat", "world");
        // only the one at the top says what the folder is
        write("from/config/instance.json", "config");
        Path to = ATLauncherImport.copyFolder(folder.resolve("from"), folder.resolve("to"), "instance.json");

        for (String file : new String[] { "instance.json", "saves/World/level.dat", "config/instance.json" }) {
            assertArrayEquals(Files.readAllBytes(folder.resolve("from").resolve(file)),
                Files.readAllBytes(to.resolve(file)));
        }
        assertThrows(IOException.class,
            () -> ATLauncherImport.copyFolder(folder.resolve("from"), to, "instance.json"), "never into a used folder");
        assertTrue(Files.exists(to.resolve("instance.json")));
    }

    @Test
    public void testNothingStaysOfACancelledCopy() throws IOException {
        write("from/instance.json", "last");
        write("from/mods/mod.jar", "mod");
        Thread.currentThread().interrupt();
        try {
            assertThrows(InterruptedIOException.class,
                () -> ATLauncherImport.copyFolder(folder.resolve("from"), folder.resolve("to"), "instance.json"));
        } finally {
            Thread.interrupted();
        }
        assertFalse(Files.exists(folder.resolve("to")));
        assertTrue(Files.exists(folder.resolve("from/mods/mod.jar")));
    }

    @Test
    public void testReplacesNoFilesThatAreHere() throws IOException {
        write("from/a.zip", "theirs");
        write("from/b.zip", "theirs");
        write("to/a.zip", "ours");
        ATLauncherImport.copyMissing(folder.resolve("from"), folder.resolve("to"));

        assertEquals("ours", new String(Files.readAllBytes(folder.resolve("to/a.zip")), StandardCharsets.UTF_8));
        assertEquals("theirs", new String(Files.readAllBytes(folder.resolve("to/b.zip")), StandardCharsets.UTF_8));
        // the backups can be the same folder in both launchers
        ATLauncherImport.copyMissing(folder.resolve("to"), folder.resolve("to"));
    }

    @Test
    public void testFindsAFreeName() throws IOException {
        assertEquals("Pack", ATLauncherImport.getFreeName("Pack", folder, name -> false));
        assertEquals("Pack 3", ATLauncherImport.getFreeName("Pack", folder,
            name -> name.equals("Pack") || name.equals("Pack 2")));
        Files.createDirectory(folder.resolve("Pack"));
        assertEquals("Pack 2", ATLauncherImport.getFreeName("Pack", folder, name -> false), "a folder nobody knows");
        assertEquals("\u2605 2", ATLauncherImport.getFreeName("\u2605", folder, name -> false), "no letters for a folder");
    }
}
