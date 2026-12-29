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
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import com.atlauncher.data.Instance;
import com.atlauncher.data.InstanceLauncher;
import com.atlauncher.data.KobytePack;
import com.atlauncher.data.minecraft.MinecraftVersion;
import com.atlauncher.data.modrinth.pack.ModrinthModpackManifest;
import com.atlauncher.utils.ImportPackUtils;

/**
 * How an instance finds the pack of ours that it came from, and what an update leaves alone.
 */
public class KobytePacksTest {
    @Test
    public void testFindsThePackByItsIdAndNotItsName() {
        List<KobytePack> packs = Arrays.asList(pack(null, "Old list", "1"), pack("abc", "Better name", "1.1"));
        KobytePack found = KobytePacks.find(packs, "abc").get();
        assertEquals("Better name", found.name);
        assertFalse(KobytePacks.find(packs, "gone").isPresent());
        assertFalse(KobytePacks.find(packs, null).isPresent());

        assertTrue(KobytePacks.isOther(found, "1.0"));
        assertTrue(KobytePacks.isOther(found, "1.2"), "a new version was taken back");
        assertFalse(KobytePacks.isOther(found, "1.1 "));
    }

    @Test
    public void testAPackCantSayThatItIsOurs(@TempDir Path folder) throws Exception {
        Files.write(folder.resolve("modrinth.index.json"),
            "{\"name\":\"Fake\",\"versionId\":\"1\",\"kobytePackId\":\"abc\"}".getBytes());
        ModrinthModpackManifest manifest = ImportPackUtils.readModrinthManifest(folder, null);
        assertEquals("Fake", manifest.name);
        assertNull(manifest.kobytePackId);
    }

    @Test
    public void testAnUpdateKeepsTheMemoryOfTheUser(@TempDir Path folder) throws Exception {
        Files.write(folder.resolve(PackDetails.FILE), "{\"formatVersion\":1,\"memory\":4096}".getBytes());
        Instance instance = new Instance(new MinecraftVersion());
        instance.launcher = new InstanceLauncher();
        instance.ROOT = folder;
        PackDetails.apply(folder, instance);
        assertEquals(4096, instance.launcher.maximumMemory);
        instance.launcher.maximumMemory = 8192;
        PackDetails.apply(folder, instance);
        assertEquals(8192, instance.launcher.maximumMemory);
    }

    private static KobytePack pack(String id, String name, String version) {
        KobytePack pack = new KobytePack();
        pack.id = id;
        pack.name = name;
        pack.version = version;
        return pack;
    }
}
