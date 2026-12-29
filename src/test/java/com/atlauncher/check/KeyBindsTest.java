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
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.stream.Collectors;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

public class KeyBindsTest {
    @TempDir
    Path folder;

    private KeyBinds write(String text) throws IOException {
        Files.write(folder.resolve("options.txt"), text.getBytes(StandardCharsets.ISO_8859_1));
        return KeyBinds.read(folder);
    }

    private String read(String file) throws IOException {
        return new String(Files.readAllBytes(folder.resolve(file)), StandardCharsets.ISO_8859_1);
    }

    private static String describe(KeyBinds keys) {
        return keys.getClashes().stream().map(same -> same.stream().map(bind -> bind.action)
            .collect(Collectors.joining("+"))).collect(Collectors.joining(","));
    }

    @Test
    public void findsOnlyRealClashes() throws IOException {
        KeyBinds keys = write("version:4000\n"
            + "key_key.drop:key.keyboard.q\nkey_key.map.open:key.keyboard.q\n"
            // with Ctrl it's another key
            + "key_key.zoom:key.keyboard.q:CONTROL\n"
            // only in menus
            + "key_key.jei.showUses:key.keyboard.q\n"
            + "key_key.a:key.keyboard.unknown\nkey_key.b:key.keyboard.unknown\n");
        assertEquals("key.drop+key.map.open", describe(keys));
    }

    @Test
    public void givesModsAFreeKeyAndMinecraftKeepsItsOwn() throws IOException {
        String before = "version:4000\nlastServer:\u00c3\u00a4\u0085\n"
            + "key_key.map.open:key.keyboard.q\nkey_key.drop:key.keyboard.q\nkey_key.reload:key.keyboard.r\n";
        KeyBinds keys = write(before);
        keys.separate();
        assertEquals("", describe(keys));
        keys.save();

        assertEquals(before.replace("map.open:key.keyboard.q", "map.open:key.keyboard.g"), read("options.txt"));
        assertEquals(before, read("options.txt.bak"));
    }

    @Test
    public void writesNumbersForOldVersions() throws IOException {
        KeyBinds keys = write("key_key.attack:-100\nkey_key.drop:16\nkey_Backpack:16\n");
        assertEquals("key.drop+Backpack", describe(keys));
        keys.separate();
        keys.save();
        assertEquals("key_key.attack:-100\nkey_key.drop:16\nkey_Backpack:19\n", read("options.txt"));
    }

    @Test
    public void changesNothingWithoutAChange() throws IOException {
        KeyBinds keys = write("key_key.drop:key.keyboard.q\n");
        keys.save();
        assertTrue(Files.notExists(folder.resolve("options.txt.bak")));
    }
}
