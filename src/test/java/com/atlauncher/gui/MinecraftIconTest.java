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
package com.atlauncher.gui;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

import com.atlauncher.data.minecraft.VersionManifestVersionType;

public class MinecraftIconTest {
    private static void check(MinecraftIcon icon, VersionManifestVersionType type, String releaseTime) {
        assertEquals(icon, MinecraftIcon.of(type, releaseTime));
    }

    @Test
    public void changesWithTheVersions() {
        check(MinecraftIcon.CLASSIC, VersionManifestVersionType.OLD_BETA, "2011-07-07T22:00:00+00:00");
        check(MinecraftIcon.CRAFTING_TABLE, VersionManifestVersionType.RELEASE, "2015-12-03T09:24:39+00:00"); // 1.8.9
        check(MinecraftIcon.GRASS, VersionManifestVersionType.SNAPSHOT, "2015-12-03T14:00:00+00:00"); // of 1.9
        check(MinecraftIcon.GRASS, VersionManifestVersionType.RELEASE, "2016-02-29T13:49:54+00:00"); // 1.9
        check(MinecraftIcon.DIRT, VersionManifestVersionType.SNAPSHOT, "2023-03-15T13:00:00+00:00");
        check(MinecraftIcon.GRASS, VersionManifestVersionType.RELEASE, "2026-12-17T10:00:00+00:00");
    }
}
