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
package com.atlauncher.data.minecraft.loaders;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;

import org.junit.jupiter.api.Test;

/**
 * The lists of versions as Forge and NeoForge really write them, without asking their servers.
 */
public class LoaderVersionsTest {
    private static final List<String> NEOFORGE = Arrays.asList("0.25w14craftmine.3-beta", "20.2.88", "21.0.9-beta",
        "21.0.167", "21.1.2", "21.8.9", "21.8.57", "21.10.1", "26.1.0.0-alpha.1+snapshot-1", "26.4.0.34-beta",
        "26.4.1.5-beta");

    private static String neoForge(String minecraft) {
        return names(LoaderVersions.parseNeoForge(NEOFORGE, minecraft));
    }

    private static String names(List<LoaderVersion> versions) {
        return versions.stream().map(v -> v.version + "=" + v.rawVersion).collect(Collectors.joining(" "));
    }

    @Test
    public void neoForgeVersionsBelongToTheirMinecraftVersion() {
        assertEquals("21.8.57=21.8.57 21.8.9=21.8.9", neoForge("1.21.8"));
        assertEquals("21.0.167=21.0.167 21.0.9=21.0.9-beta", neoForge("1.21"));
        assertEquals("21.1.2=21.1.2", neoForge("1.21.1"));
        assertEquals("26.4.0.34=26.4.0.34-beta", neoForge("26.4"));
        assertEquals("26.4.1.5=26.4.1.5-beta", neoForge("26.4.1"));
        assertEquals("", neoForge("26.1"));
        assertEquals("", neoForge("26.1-snapshot-1"));
        assertEquals("", neoForge("1.12.2"));
        assertEquals("47.1.106=1.20.1-47.1.106 47.1.5=1.20.1-47.1.5", names(LoaderVersions
            .parseNeoForge(Arrays.asList("1.20.1-47.1.5", "1.20.1-47.1.106", "47.1.82"), "1.20.1")));
    }

    @Test
    public void forgeVersionsAreNewestFirstAndKeepTheirFullName() {
        List<LoaderVersion> versions = LoaderVersions.parseForge(
            Arrays.asList("1.7.10-10.13.0.1150", "1.7.10-10.13.4.1614-1.7.10"), "10.13.4.1614");

        assertEquals("10.13.4.1614=1.7.10-10.13.4.1614-1.7.10 10.13.0.1150=1.7.10-10.13.0.1150", names(versions));
        assertEquals("10.13.4.1614 (Recommended)", versions.get(0).toString());
    }
}
