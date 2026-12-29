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
package com.atlauncher.skins;

import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.Iterator;

import javax.imageio.ImageIO;
import javax.imageio.ImageReader;
import javax.imageio.stream.ImageInputStream;

import com.google.common.hash.Hasher;
import com.google.common.hash.Hashing;

/**
 * Reads the pictures of skins and capes, and knows how a skin is laid out.
 */
public final class SkinImage {
    /**
     * A skin is a few kilobytes. More than this is something else.
     */
    public static final int MAX_BYTES = 1024 * 1024;

    /**
     * Where Minecraft 1.8 and newer look for the left leg and arm. Skins from before only have the right ones, which
     * the game mirrors, part by part: from x, from y, to x, to y, width, height.
     */
    private static final int[][] MIRRORED = {
        { 4, 16, 20, 48, 4, 4 }, { 8, 16, 24, 48, 4, 4 }, { 0, 20, 24, 52, 4, 12 }, { 4, 20, 20, 52, 4, 12 },
        { 8, 20, 16, 52, 4, 12 }, { 12, 20, 28, 52, 4, 12 }, { 44, 16, 36, 48, 4, 4 }, { 48, 16, 40, 48, 4, 4 },
        { 40, 20, 40, 52, 4, 12 }, { 44, 20, 36, 52, 4, 12 }, { 48, 20, 32, 52, 4, 12 }, { 52, 20, 44, 52, 4, 12 },
    };

    private SkinImage() {}

    /**
     * @throws IOException if it isn't a skin that Minecraft accepts
     */
    public static BufferedImage read(byte[] file) throws IOException {
        BufferedImage image = readAny(file, 64);
        if (image.getWidth() != 64 || (image.getHeight() != 64 && image.getHeight() != 32)) {
            throw new IOException("A skin has 64x64 or 64x32 pixels, not " + image.getWidth() + "x"
                + image.getHeight());
        }
        return image;
    }

    /**
     * Capes of other providers can be bigger than Minecraft's
     */
    public static BufferedImage readCape(byte[] file) throws IOException {
        return readAny(file, 2048);
    }

    /**
     * Looks at the size before reading the pixels, because a tiny file can claim to be a gigantic picture
     */
    private static BufferedImage readAny(byte[] file, int maxSize) throws IOException {
        if (file.length > MAX_BYTES) {
            throw new IOException("The file is too big");
        }
        try (ImageInputStream in = ImageIO.createImageInputStream(new ByteArrayInputStream(file))) {
            Iterator<ImageReader> readers = ImageIO.getImageReadersByFormatName("png");
            ImageReader reader = readers.next();
            try {
                reader.setInput(in);
                if (reader.getWidth(0) > maxSize || reader.getHeight(0) > maxSize) {
                    throw new IOException("The picture is too big");
                }
                return copy(reader.read(0));
            } finally {
                reader.dispose();
            }
        } catch (RuntimeException e) {
            // the reader throws these for some broken files
            throw new IOException("Not a picture that can be read", e);
        }
    }

    /**
     * With see-through pixels, no matter how the file was saved
     */
    public static BufferedImage copy(BufferedImage image) {
        BufferedImage copy = new BufferedImage(image.getWidth(), image.getHeight(), BufferedImage.TYPE_INT_ARGB);
        for (int y = 0; y < image.getHeight(); y++) {
            for (int x = 0; x < image.getWidth(); x++) {
                copy.setRGB(x, y, image.getRGB(x, y));
            }
        }
        return copy;
    }

    public static byte[] write(BufferedImage image) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        ImageIO.write(image, "png", out);
        return out.toByteArray();
    }

    /**
     * Of the pixels, not the file: Minecraft's server saves the same skin in a different way
     */
    public static String hash(BufferedImage image) {
        Hasher hasher = Hashing.sha256().newHasher().putInt(image.getHeight());
        for (int y = 0; y < image.getHeight(); y++) {
            for (int x = 0; x < image.getWidth(); x++) {
                int pixel = image.getRGB(x, y);
                // what can't be seen has no colour
                hasher.putInt(pixel >>> 24 == 0 ? 0 : pixel);
            }
        }
        return hasher.hash().toString().substring(0, 32);
    }

    /**
     * Skins for slim arms leave the fourth column of the arm's back empty
     */
    public static boolean isSlim(BufferedImage image) {
        if (image.getHeight() != 64) {
            return false;
        }
        for (int y = 20; y < 32; y++) {
            if (image.getRGB(54, y) >>> 24 != 0 || image.getRGB(55, y) >>> 24 != 0) {
                return false;
            }
        }
        return true;
    }

    /**
     * @return 64x64, with a left arm and leg, as the game shows it
     */
    public static BufferedImage toModern(BufferedImage image) {
        if (image.getHeight() == 64) {
            return copy(image);
        }

        BufferedImage modern = new BufferedImage(64, 64, BufferedImage.TYPE_INT_ARGB);
        modern.getRaster().setRect(copy(image).getRaster());
        for (int[] part : MIRRORED) {
            for (int y = 0; y < part[5]; y++) {
                for (int x = 0; x < part[4]; x++) {
                    modern.setRGB(part[2] + part[4] - 1 - x, part[3] + y, image.getRGB(part[0] + x, part[1] + y));
                }
            }
        }

        // old skins without a hat often have one solid colour there, which the game leaves away
        boolean hasHat = false;
        for (int y = 0; y < 16 && !hasHat; y++) {
            for (int x = 32; x < 64 && !hasHat; x++) {
                hasHat = image.getRGB(x, y) >>> 24 < 128;
            }
        }
        if (!hasHat) {
            for (int y = 0; y < 16; y++) {
                for (int x = 32; x < 64; x++) {
                    modern.setRGB(x, y, 0);
                }
            }
        }
        return modern;
    }
}
