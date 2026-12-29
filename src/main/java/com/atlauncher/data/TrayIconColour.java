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
package com.atlauncher.data;

import java.awt.Graphics2D;
import java.awt.Image;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;

import com.atlauncher.utils.Utils;

/**
 * The colour of the icon in the tray, a setting of the user.
 */
public enum TrayIconColour {
    /** On Linux the desktop's own colour, unless all other icons are coloured. Coloured everywhere else. */
    AUTOMATIC, COLOURED, WHITE, BLACK;

    /**
     * Draws the icon. The automatic one is in colour here, because {@link com.atlauncher.dbus.LinuxTrayIcon} replaces
     * it with a symbol where that is possible.
     *
     * @param size width and height in pixels
     */
    public BufferedImage getImage(int size) {
        boolean monochrome = this == WHITE || this == BLACK;
        Image source = Utils.getImage(monochrome ? "/assets/image/tray-monochrome.png" : "/assets/image/icon.png");

        BufferedImage image = new BufferedImage(size, size, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = image.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
        g.drawImage(source, 0, 0, size, size, null);
        g.dispose();

        if (this == BLACK) {
            // the picture is white, so only how see-through each pixel is has to stay
            for (int y = 0; y < size; y++) {
                for (int x = 0; x < size; x++) {
                    image.setRGB(x, y, image.getRGB(x, y) & 0xFF000000);
                }
            }
        }
        return image;
    }
}
