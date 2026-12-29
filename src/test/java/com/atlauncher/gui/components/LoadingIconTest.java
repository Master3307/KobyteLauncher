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
package com.atlauncher.gui.components;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.Graphics2D;
import java.awt.image.BufferedImage;

import org.junit.jupiter.api.Test;

public class LoadingIconTest {
    @Test
    public void startsAndEndsWithoutBlocks() {
        for (int index = 0; index < 8; index++) {
            assertEquals(0, LoadingIcon.getOpacity(index, 0));
            assertEquals(0, LoadingIcon.getOpacity(index, LoadingIcon.LOOP), 0.001);
        }
    }

    @Test
    public void showsTheWholeLogoInBetween() {
        for (int index = 0; index < 8; index++) {
            assertEquals(1, LoadingIcon.getOpacity(index, 1.7));
            assertEquals(0, LoadingIcon.getY(index, 1.7));
        }
        assertEquals(0, LoadingIcon.getRise(0.9));
        assertEquals(1, LoadingIcon.getRise(1.7));
    }

    @Test
    public void blocksFallThroughTheGround() {
        assertTrue(LoadingIcon.getY(0, 0.1) < 0);
        assertTrue(LoadingIcon.getY(0, 2.3) > 0);
    }

    @Test
    public void canBeDrawnWithoutAWindow() {
        BufferedImage image = new BufferedImage(24, 24, BufferedImage.TYPE_INT_ARGB);
        Graphics2D graphics = image.createGraphics();
        new LoadingIcon(24).paintIcon(null, graphics, 0, 0);
        graphics.dispose();
    }
}
