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
package com.atlauncher.themes;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.awt.Color;
import java.awt.Rectangle;
import java.io.IOException;

import javax.imageio.ImageIO;

import org.junit.jupiter.api.Test;

import com.atlauncher.App;

/**
 * The colours of the logo.
 */
public class CubeTest {
    private static final Color PURPLE = new Color(0x7C3AED);
    private static final Color BLACK = new Color(0x262626);

    private static String recolour(int pixel, Color block, Color cubes) {
        return Integer.toHexString(Cube.recolour(pixel, block, cubes));
    }

    @Test
    public void keepsTheLogoInItsOwnColours() {
        for (int pixel : new int[] { 0xFFF57900, 0xFF6A6A6A, 0xFF4A4A4A, 0xFF333333, 0x00000000 }) {
            assertEquals(Integer.toHexString(pixel), recolour(pixel, new Color(0xF57900), new Color(0x6A6A6A)));
        }
    }

    @Test
    public void changesTheBlockAndTheCubes() {
        assertEquals("ff7c3aed", recolour(0xFFF57900, PURPLE, BLACK));
        assertEquals("ff262626", recolour(0xFF6A6A6A, PURPLE, BLACK));
        assertEquals("ff121212", recolour(0xFF333333, PURPLE, BLACK));
        // the block's top stays lighter and its right side darker
        assertEquals("ffa777f9", recolour(0xFFFFA64D, PURPLE, BLACK));
        assertEquals("ff5528a3", recolour(0xFFA85400, PURPLE, BLACK));
        // see-through edges stay see-through
        assertEquals("807c3aed", recolour(0x80F57900, PURPLE, BLACK));
    }

    /**
     * The surface is laid over the block by this
     */
    @Test
    public void findsTheBlockInThePictures() throws IOException {
        for (String name : new String[] { "icon", "default-image" }) {
            Rectangle block = Cube.findBlock(ImageIO.read(App.class.getResource("/assets/image/" + name + ".png")));
            assertEquals(80 / 69.28, block.getHeight() / block.getWidth(), 0.06, name);
        }
    }

    /**
     * The same numbers as lit() in website/src/brand3d/surface.ts
     */
    @Test
    public void lightsAColourLikeTheWebsite() {
        Color orange = new Color(0xF57900);
        assertEquals(orange, CubeSurface.lit(orange, 0.5));
        assertEquals(new Color(255, 234, 96), CubeSurface.lit(orange, 0.9));
        assertEquals(new Color(200, 74, 0), CubeSurface.lit(orange, 0.2));
    }
}
