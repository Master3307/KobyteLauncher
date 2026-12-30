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

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.Image;
import java.awt.Rectangle;
import java.awt.Window;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import java.util.concurrent.ConcurrentHashMap;

import javax.imageio.ImageIO;
import javax.swing.ImageIcon;
import javax.swing.UIManager;

import com.atlauncher.App;
import com.atlauncher.utils.Utils;

/**
 * Gives our logo the colours of the theme, or those the user picked. The same rule colours the pictures of the website's
 * brand page, see website/src/brandColours.ts.
 */
public final class Cube {
    /**
     * The colours in our picture files, see branding/make.mjs.
     */
    private static final Color ORANGE = new Color(0xF57900);
    private static final Color GREY = new Color(0x6A6A6A);
    /**
     * The files that get other colours when the launcher loads them.
     */
    private static final List<String> PICTURES = Arrays.asList("/assets/image/icon.png", "/assets/image/icon-osx.png",
        "/assets/image/default-image.png", "/assets/image/modpack-platform/kobyte.png");
    /**
     * Icons that were made already, by their file and colours, or by their theme.
     */
    private static final Map<String, ImageIcon> ICONS = new ConcurrentHashMap<>();

    private Cube() {
    }

    /**
     * The block in the middle.
     */
    public static Color getBlock() {
        return choose(App.settings == null ? null : App.settings.cubeBlockColour, "Cube.block", ORANGE);
    }

    /** The brightest side of the cubes around the block. */
    public static Color getCubes() {
        return choose(App.settings == null ? null : App.settings.cubeCubesColour, "Cube.cubes", GREY);
    }

    /**
     * The user's own colour, else the theme's, else our logo's.
     *
     * @param own null if the user picked none
     */
    private static Color choose(Color own, String key, Color fallback) {
        Color colour = own != null ? own : UIManager.getColor(key);
        return colour != null ? colour : fallback;
    }

    /**
     * @return if this picture shows the logo and has to be recoloured
     */
    public static boolean isIn(String path) {
        return PICTURES.contains(path);
    }

    /**
     * A picture with the logo in its present colours, at its full size.
     */
    public static ImageIcon getIcon(String path) {
        // the other pictures are shown as small icons
        boolean isDetailed = path.equals("/assets/image/default-image.png") && CubeSurface.isOn();
        return ICONS.computeIfAbsent(path + getBlock().getRGB() + getCubes().getRGB() + isDetailed,
            key -> new ImageIcon(isDetailed ? getDetailed(path) : Utils.getImage(path)));
    }

    /**
     * A picture with the logo in its present colours, and with the glowing surface on its block. That is where the picture
     * has our orange, and as wide as two edges seen from the corner.
     */
    private static BufferedImage getDetailed(String path) {
        BufferedImage image = Utils.getImage(path);
        BufferedImage original;
        try (InputStream file = App.class.getResourceAsStream(path)) {
            original = ImageIO.read(file);
        } catch (IOException e) {
            return image;
        }
        Rectangle block = findBlock(original);
        if (block != null) {
            Graphics2D graphics = image.createGraphics();
            CubeSurface.paint(graphics, block.getCenterX(), block.getCenterY(), block.width / 69.28, 1, getBlock(), 1);
            graphics.dispose();
        }
        return image;
    }

    /**
     * @return null if there is no orange in it
     */
    static Rectangle findBlock(BufferedImage image) {
        Rectangle found = null;
        for (int y = 0; y < image.getHeight(); y++) {
            for (int x = 0; x < image.getWidth(); x++) {
                int pixel = image.getRGB(x, y);
                if (pixel >>> 24 > 127 && (pixel >> 16 & 0xFF) - (pixel & 0xFF) > 120) {
                    Rectangle here = new Rectangle(x, y, 1, 1);
                    found = found == null ? here : found.union(here);
                }
            }
        }
        return found;
    }

    /** Changes the windows that are already open. */
    public static void refreshWindows() {
        for (Window window : Window.getWindows()) {
            if (!window.getIconImages().isEmpty()) {
                window.setIconImage(Utils.getImage("/assets/image/icon.png"));
            }
        }
    }

    /** The logo as a button or label. The surface only comes from 64 pixels on. */
    public static ImageIcon getIcon(int size) {
        String path = "/assets/image/icon.png";
        BufferedImage image = size >= 64 && CubeSurface.isOn() ? getDetailed(path) : Utils.getImage(path);
        return new ImageIcon(image.getScaledInstance(size, size, Image.SCALE_SMOOTH));
    }

    /**
     * The logo in its own colours, made small once. The settings recolour it for every theme when they open, which took
     * long with the big picture.
     */
    private static final class SmallLogo {
        private static final BufferedImage IMAGE = new BufferedImage(20, 20, BufferedImage.TYPE_INT_ARGB);

        static {
            Image image = new ImageIcon(App.class.getResource("/assets/image/icon.png")).getImage();
            Graphics2D graphics = IMAGE.createGraphics();
            graphics.drawImage(new ImageIcon(image.getScaledInstance(20, 20, Image.SCALE_SMOOTH)).getImage(), 0, 0,
                null);
            graphics.dispose();
        }
    }

    /** The logo as another theme has it, without loading that theme. */
    public static ImageIcon getThemeIcon(String theme) {
        return ICONS.computeIfAbsent(theme, key -> {
            Properties colours = new Properties();
            try (InputStream file = App.class.getResourceAsStream("/" + theme.replace('.', '/') + ".properties")) {
                colours.load(file);
                Color block = Color.decode(colours.getProperty("Cube.block", "#f57900"));
                Color cubes = Color.decode(colours.getProperty("Cube.cubes", "#6a6a6a"));
                return new ImageIcon(recolour(SmallLogo.IMAGE, block, cubes));
            } catch (IOException e) {
                throw new UncheckedIOException(e);
            }
        });
    }

    /**
     * A copy of a picture with the logo, in its present colours.
     */
    public static BufferedImage recolour(BufferedImage image) {
        return recolour(image, getBlock(), getCubes());
    }

    private static BufferedImage recolour(BufferedImage image, Color block, Color cubes) {
        int width = image.getWidth();
        int height = image.getHeight();
        int[] pixels = image.getRGB(0, 0, width, height, null, 0, width);
        for (int i = 0; i < pixels.length; i++) {
            pixels[i] = recolour(pixels[i], block, cubes);
        }
        BufferedImage result = new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB);
        result.setRGB(0, 0, width, height, pixels, 0, width);
        return result;
    }

    /** Every colour in the logo is a grey plus some of its orange (#f57900). Both parts are replaced separately. */
    static int recolour(int pixel, Color block, Color cubes) {
        int grey = pixel & 0xFF;
        double orange = Math.max(0, ((pixel >> 16 & 0xFF) - grey) / 245.0);
        // the grey in a light orange is its brightness and not a cube
        double isGrey = Math.max(0, 1 - 2 * orange);
        return (pixel & 0xFF000000) | part(grey, orange, isGrey, block.getRed(), cubes.getRed()) << 16
            | part(grey, orange, isGrey, block.getGreen(), cubes.getGreen()) << 8
            | part(grey, orange, isGrey, block.getBlue(), cubes.getBlue());
    }

    /**
     * One of red, green and blue.
     */
    private static int part(int grey, double orange, double isGrey, int block, int cubes) {
        double cube = grey + ((double) cubes * grey / GREY.getRed() - grey) * isGrey;
        return (int) Math.min(255, Math.round(cube + block * orange));
    }
}
