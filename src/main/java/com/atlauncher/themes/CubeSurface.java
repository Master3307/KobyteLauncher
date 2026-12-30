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

import java.awt.AlphaComposite;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.TexturePaint;
import java.awt.geom.AffineTransform;
import java.awt.geom.Rectangle2D;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.InputStream;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import javax.imageio.ImageIO;

import com.atlauncher.App;
import com.atlauncher.managers.LogManager;

/**
 * The glowing surface of the block in the middle of our logo, as on the website. Only where the cube is large: on small
 * icons it would look like dirt. It doesn't move, so it costs next to nothing.
 * <p>
 * The picture file is only its brightness, made by branding/make.mjs. {@link #lit} gives it a colour and is the same as
 * in website/src/brand3d/surface.ts, so change both together.
 */
public final class CubeSurface {
    /**
     * The sides of a block whose edge is 40 long, by their corners at the start, to the right and downwards: its top, left
     * and right side
     */
    private static final double[][] SIDES = { { 0, -40, 34.64, -20, -34.64, -20 }, { 0, 0, 0, 40, -34.64, -20 },
        { 0, 40, 34.64, 20, 0, 0 } };
    /**
     * A little light on the top and shade on the right
     */
    private static final Color[] SHADES = { new Color(255, 255, 255, 18), null, new Color(0, 0, 0, 36) };
    /**
     * The surface by its colour and size
     */
    private static final Map<String, BufferedImage> PAINTED = new ConcurrentHashMap<>();

    private CubeSurface() {}

    /**
     * @return false if the user wants the clean cube
     */
    public static boolean isOn() {
        return App.settings == null || App.settings.detailedCube;
    }

    /**
     * Lays it over a block that is already painted.
     *
     * @param scale    how many of the graphics' units one of the block's has. An edge of the block has 40.
     * @param pixels   how many pixels one of the graphics' units has
     * @param strength from 0, where nothing is seen, to 1
     */
    public static void paint(Graphics2D graphics, double centreX, double centreY, double scale, double pixels,
        Color colour, double strength) {
        BufferedImage surface = get(colour, 40 * scale * pixels);
        if (surface == null || strength <= 0) {
            return;
        }
        for (int side = 0; side < SIDES.length; side++) {
            double[] corners = SIDES[side];
            Graphics2D g = (Graphics2D) graphics.create();
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
            g.setComposite(AlphaComposite.SrcOver.derive((float) strength));
            g.translate(centreX, centreY);
            g.scale(scale, scale);
            // from here on, the side is a square from 0 to 1
            g.transform(new AffineTransform(corners[2] - corners[0], corners[3] - corners[1], corners[4] - corners[0],
                corners[5] - corners[1], corners[0], corners[1]));
            Rectangle2D square = new Rectangle2D.Double(0, 0, 1, 1);
            g.setPaint(new TexturePaint(surface, square));
            g.fill(square);
            if (SHADES[side] != null) {
                g.setPaint(SHADES[side]);
                g.fill(square);
            }
            g.dispose();
        }
    }

    /**
     * @param edge how long an edge of the block is on the screen. Much smaller than the picture, it would flicker, so it
     *             is made smaller before.
     * @return null if the file is missing, the cube then stays clean
     */
    private static BufferedImage get(Color colour, double edge) {
        BufferedImage light = Light.IMAGE;
        if (light == null) {
            return null;
        }
        int step = 1;
        while (light.getWidth() / (step * 2) >= edge * 1.2 && step < 16) {
            step *= 2;
        }
        int each = step;
        return PAINTED.computeIfAbsent(colour.getRGB() + " " + each, key -> {
            int size = light.getWidth() / each;
            BufferedImage image = new BufferedImage(size, size, BufferedImage.TYPE_INT_RGB);
            for (int y = 0; y < size; y++) {
                for (int x = 0; x < size; x++) {
                    int sum = 0;
                    for (int index = 0; index < each * each; index++) {
                        sum += light.getRaster().getSample(x * each + index % each, y * each + index / each, 0);
                    }
                    image.setRGB(x, y, lit(colour, sum / 255.0 / (each * each)).getRGB());
                }
            }
            return image;
        });
    }

    /**
     * A colour with this much light in it: at 0.5 it stays, darker below, and first stronger and then almost white above
     */
    static Color lit(Color colour, double brightness) {
        int[] parts = { colour.getRed(), colour.getGreen(), colour.getBlue() };
        double pale = Math.min(parts[0], Math.min(parts[1], parts[2])) / 255.0;
        double light = brightness + (0.5 - brightness) * pale * 0.55 - pale * 0.08;
        double strength = light < 0.5 ? 0.72 + 0.56 * light : 1 + (light - 0.5) * 1.7;
        double share = Math.max(0, Math.min(1, (light - 0.72) / 0.38));
        double white = share * share * (3 - 2 * share) * 0.7;
        double deep = 1 + Math.max(0, 0.5 - light) * 1.4;
        for (int index = 0; index < 3; index++) {
            double own = Math.min(255,
                255 * Math.pow(parts[index] / 255.0, deep) * strength + Math.max(0, light - 0.5) * 50);
            parts[index] = (int) Math.max(0, Math.min(255, Math.round(own + (255 - own) * white)));
        }
        return new Color(parts[0], parts[1], parts[2]);
    }

    /**
     * Read when it is needed for the first time
     */
    private static final class Light {
        private static final BufferedImage IMAGE = read();

        private static BufferedImage read() {
            try (InputStream file = App.class.getResourceAsStream("/assets/image/surface.png")) {
                return ImageIO.read(file);
            } catch (IOException | IllegalArgumentException e) {
                LogManager.logStackTrace("The surface of the cube can't be read", e, false);
                return null;
            }
        }
    }
}
