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
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

public class VersionRangeTest {
    @Test
    public void testFabricRanges() {
        assertTrue(VersionRange.fabric("*", "1.0"));
        assertTrue(VersionRange.fabric(">=0.5 <0.7", "0.6.13+mc1.21.4"));
        assertFalse(VersionRange.fabric(">=0.5 <0.7", "0.7.0"));
        assertTrue(VersionRange.fabric("1.21.x", "1.21.4"));
        assertFalse(VersionRange.fabric("1.21.x", "1.22"));
        assertTrue(VersionRange.fabric("26.2", "26.2.0"));
        assertTrue(VersionRange.fabric("~1.2.3", "1.2.9"));
        assertFalse(VersionRange.fabric("~1.2.3", "1.3.0"));
        assertTrue(VersionRange.fabric("^1.2.3", "1.9.0"));
        assertFalse(VersionRange.fabric("^1.2.3", "2.0.0"));
        assertTrue(VersionRange.fabric("<1.6.0", "1.6.0-beta.2"));
        assertTrue(VersionRange.fabric(">1.6.0-beta.2", "1.6.0-beta.10"));
        assertTrue(VersionRange.fabric(">=1.21-", "1.21-alpha.1"));
        // the plus and what follows doesn't count
        assertTrue(VersionRange.fabric(">=0.152.1+26.2", "0.152.1+26.1"));
    }

    @Test
    public void testMavenRanges() {
        assertTrue(VersionRange.maven("[1.2,2)", "1.2"));
        assertFalse(VersionRange.maven("[1.2,2)", "2.0"));
        assertFalse(VersionRange.maven("(1.2,)", "1.2.0"));
        assertTrue(VersionRange.maven("[26.2.0.0-beta,)", "26.2.0.3-beta"));
        assertFalse(VersionRange.maven("[47.2,)", "47.1.106"));
        assertTrue(VersionRange.maven("[1.0],[1.5,)", "1.7"));
        assertFalse(VersionRange.maven("[1.0],[1.5,)", "1.2"));
        assertFalse(VersionRange.maven("[6.0.306,)", "1.21.1-6.0.306"));
        // without brackets it is only a recommendation
        assertTrue(VersionRange.maven("3.0", "1.0"));
        assertEquals(-1, Integer.signum(VersionRange.compareMaven("1.0-rc1", "1.0")));
        assertEquals(-1, Integer.signum(VersionRange.compareMaven("20260101120000", "20270101120000")));
    }

    @Test
    public void testWhatCantBeUnderstoodFits() {
        assertTrue(VersionRange.fabric(">=1.2", "b7-something"));
        assertTrue(VersionRange.fabric(">=what", "1.0"));
        assertTrue(VersionRange.maven("", "1.0"));
    }

    @Test
    public void testSaysARangeInWords() {
        assertEquals("1.16.5 or newer, older than 1.17", VersionRange.describe("[1.16.5,1.17)"));
        assertEquals("1.16.5", VersionRange.describe("[1.16.5]"));
        assertEquals("older than 1.13", VersionRange.describe("[,1.13)"));
        assertEquals("1 or 2 or newer", VersionRange.describe("[1],[2,)"));
        assertEquals("1.21 or newer, older than 1.22", VersionRange.describe(">=1.21 <1.22-"));
        assertEquals("0.6.x", VersionRange.describe("0.6.x"));
        assertEquals("~1.21", VersionRange.describe("~1.21"));
    }
}
