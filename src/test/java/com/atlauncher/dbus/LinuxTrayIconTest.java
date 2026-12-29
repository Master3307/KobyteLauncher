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
package com.atlauncher.dbus;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.nio.ByteBuffer;
import java.util.Arrays;
import java.util.List;

import org.junit.jupiter.api.Test;

import com.google.common.primitives.Bytes;

/**
 * Tells icons in one colour from coloured ones.
 */
public class LinuxTrayIconTest {
    @Test
    public void testOnlyIconsThatAreMostlyColouredCountAsColoured() {
        assertEquals(true, LinuxTrayIcon.isMonochrome(picture(0xFFFFFFFF, 0)));
        assertEquals(true, LinuxTrayIcon.isMonochrome(picture(0xFFFFFFFF, 10)));
        assertEquals(false, LinuxTrayIcon.isMonochrome(picture(0xFFFFFFFF, 40)));
        // invisible pixels don't count, whatever colour they have
        assertEquals(false, LinuxTrayIcon.isMonochrome(picture(0x00FFFFFF, 10)));
        assertEquals(true, LinuxTrayIcon.isMonochrome(picture(0xFF222222, 0)));
    }

    private static List<Byte> picture(int background, int redPixels) {
        int[] pixels = new int[100];
        Arrays.fill(pixels, background);
        Arrays.fill(pixels, 0, redPixels, 0xFFF04747);
        ByteBuffer bytes = ByteBuffer.allocate(400);
        bytes.asIntBuffer().put(pixels);
        return Bytes.asList(bytes.array());
    }
}
