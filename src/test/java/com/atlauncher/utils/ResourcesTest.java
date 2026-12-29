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

import java.awt.Font;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The fonts the launcher brings along.
 */
public class ResourcesTest {
    @Test
    public void testOurFontsUseTheSystemsLettersForWhatTheyLack() {
        Font system = new Font(Font.SANS_SERIF, Font.PLAIN, 12);

        for (String name : new String[]{"OpenSans-Regular", "Oswald-Regular"}) {
            Font font = Resources.makeFont(name).deriveFont(Font.PLAIN, 12f);

            assertEquals(name.replace("-Regular", ""), font.getFamily().replace(" ", ""));
            assertTrue(font.canDisplay('A'));
            if (OS.isMac()) {
                continue; // see Resources.withSystemFallback
            }
            for (char letter : "丧日한".toCharArray()) {
                assertEquals(system.canDisplay(letter), font.canDisplay(letter), name + " " + letter);
            }
        }
    }
}
