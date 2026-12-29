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
import java.awt.image.DataBufferInt;
import java.util.Arrays;
import java.util.Collections;
import java.util.Set;

/**
 * Draws a player in 3D, without the graphics card: the model has only about 70 rectangles. It knows for each pixel of
 * the picture where it is on the skin, so the skin can be painted on the model itself.
 * <p>
 * The measures are those of Minecraft: the head is 8 wide, the player 32 high. X goes right, Y down and Z to the viewer.
 */
public class SkinModel {
    /**
     * What the player does
     */
    public enum Animation {
        STANDING, WALKING, RUNNING, WAVING, CROUCHING, SITTING, FLYING
    }

    private static final int HEAD = 0;
    private static final int BODY = 1;
    private static final int RIGHT_ARM = 2;
    private static final int LEFT_ARM = 3;
    private static final int RIGHT_LEG = 4;
    private static final int LEFT_LEG = 5;
    private static final int CAPE = 6;

    /**
     * Where the parts turn: x, y, z
     */
    private static final double[][] JOINTS = { { 0, 8, 0 }, { 0, 20, 0 }, { -5, 10, 0 }, { 5, 10, 0 }, { -2, 20, 0 },
        { 2, 20, 0 }, { 0, 8, -2 } };

    /**
     * Where each part is on the skin: u and v of the inner layer, then of the outer one
     */
    private static final int[][] TEXTURES = { { 0, 0, 32, 0 }, { 16, 16, 16, 32 }, { 40, 16, 40, 32 },
        { 32, 48, 48, 48 }, { 0, 16, 0, 32 }, { 16, 48, 0, 48 } };

    public double yaw = 0.5;
    public double pitch = 0.15;
    public Animation animation = Animation.STANDING;

    /**
     * Seconds since the animation started
     */
    public double time;
    public boolean isSlim;
    public boolean hasOuterLayer = true;

    /**
     * At night only the glowing pixels are bright
     */
    public boolean isNight;

    private int[] skin = new int[64 * 64];
    private int[] cape;
    private int capeWidth;
    private int capeScale;
    private Set<Integer> glowing = Collections.emptySet();

    private int width;
    private int height;
    private int[] pixels;
    private float[] depths;

    /**
     * For each pixel, which one of the skin it shows, or -1
     */
    private int[] places;

    private final double[][] angles = new double[7][3];
    private double lift;

    /**
     * @param image 64x64, see {@link SkinImage#toModern}
     */
    public void setSkin(BufferedImage image, Set<Integer> glowing) {
        skin = image.getRGB(0, 0, 64, 64, null, 0, 64);
        this.glowing = glowing;
    }

    /**
     * @param image of any provider, or null. They all start at the top left, but the rest around the cape can be cut off.
     */
    public void setCape(BufferedImage image) {
        if (image == null) {
            cape = null;
            return;
        }
        capeScale = 1;
        while (64 * capeScale < image.getWidth() || 32 * capeScale < image.getHeight()) {
            capeScale *= 2;
        }
        capeWidth = 64 * capeScale;
        cape = new int[capeWidth * 32 * capeScale];
        image.getRGB(0, 0, image.getWidth(), image.getHeight(), cape, 0, capeWidth);
    }

    /**
     * @return the player in the middle, everything else see-through
     */
    public synchronized BufferedImage draw(int width, int height) {
        this.width = width;
        this.height = height;
        BufferedImage image = new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB);
        pixels = ((DataBufferInt) image.getRaster().getDataBuffer()).getData();
        depths = new float[width * height];
        places = new int[width * height];
        Arrays.fill(depths, Float.NEGATIVE_INFINITY);
        Arrays.fill(places, -1);

        move();
        // what can be looked through comes last, on top of what is behind it
        for (boolean isSolid : new boolean[] { true, false }) {
            int arm = isSlim ? 3 : 4;
            drawPart(HEAD, -4, 0, -4, 8, 8, 8, 0.5, isSolid);
            drawPart(BODY, -4, 8, -2, 8, 12, 4, 0.25, isSolid);
            drawPart(RIGHT_ARM, -4 - arm, 8, -2, arm, 12, 4, 0.25, isSolid);
            drawPart(LEFT_ARM, 4, 8, -2, arm, 12, 4, 0.25, isSolid);
            drawPart(RIGHT_LEG, -4, 20, -2, 4, 12, 4, 0.25, isSolid);
            drawPart(LEFT_LEG, 0, 20, -2, 4, 12, 4, 0.25, isSolid);
            if (cape != null) {
                drawCape(isSolid);
            }
        }
        return image;
    }

    /**
     * @return the place on the skin that was drawn there, x + 64 * y, or -1. Not for the cape.
     */
    public synchronized int getPlace(int x, int y) {
        return places == null || x < 0 || y < 0 || x >= width || y >= height ? -1 : places[y * width + x];
    }

    /**
     * Bends the parts for this moment. The angles are around X, Y and Z.
     */
    private void move() {
        for (double[] angle : angles) {
            Arrays.fill(angle, 0);
        }
        lift = 0;
        angles[CAPE][0] = -0.12;
        double breath = Math.sin(time * 1.7) * 0.03;
        angles[RIGHT_ARM][2] = 0.05 + breath;
        angles[LEFT_ARM][2] = -0.05 - breath;

        switch (animation) {
            case WALKING:
            case RUNNING:
                boolean runs = animation == Animation.RUNNING;
                double step = Math.cos(time * (runs ? 11 : 6.5)) * (runs ? 1.1 : 0.6);
                angles[RIGHT_ARM][0] = step;
                angles[LEFT_ARM][0] = -step;
                angles[RIGHT_LEG][0] = -step;
                angles[LEFT_LEG][0] = step;
                angles[CAPE][0] = (runs ? -1 : -0.45) + Math.sin(time * (runs ? 22 : 13)) * 0.05;
                lift = runs ? Math.abs(Math.sin(time * 11)) : 0;
                break;
            case WAVING:
                angles[LEFT_ARM][2] = -2.7 + Math.sin(time * 9) * 0.3;
                angles[HEAD][2] = Math.sin(time * 4.5) * 0.06;
                break;
            case CROUCHING:
                angles[BODY][0] = -0.4;
                break;
            case SITTING:
                angles[RIGHT_LEG][0] = angles[LEFT_LEG][0] = 1.4;
                angles[RIGHT_LEG][1] = -0.2;
                angles[LEFT_LEG][1] = 0.2;
                angles[RIGHT_ARM][0] = angles[LEFT_ARM][0] = 0.6;
                lift = -9;
                break;
            case FLYING:
                angles[RIGHT_LEG][0] = Math.sin(time * 2.5) * 0.12 - 0.1;
                angles[LEFT_LEG][0] = -Math.sin(time * 2.5) * 0.12 - 0.1;
                angles[RIGHT_ARM][2] = 0.35 + Math.sin(time * 2) * 0.08;
                angles[LEFT_ARM][2] = -0.35 - Math.sin(time * 2) * 0.08;
                angles[CAPE][0] = -0.4 + Math.sin(time * 5) * 0.06;
                lift = 0.5 + Math.sin(time * 2) * 1.2;
                break;
            default:
        }
    }

    private void drawPart(int part, double x, double y, double z, int w, int h, int d, double bigger,
        boolean isSolid) {
        int[] uv = TEXTURES[part];
        drawBox(part, x, y, z, w, h, d, 0, uv[0], uv[1], isSolid);
        if (hasOuterLayer) {
            drawBox(part, x, y, z, w, h, d, bigger, uv[2], uv[3], isSolid);
        }
    }

    /**
     * All six sides, laid out like every box in Minecraft: right, front, left and back in a row, top and bottom above
     */
    private void drawBox(int part, double x, double y, double z, int w, int h, int d, double b, int u, int v,
        boolean isSolid) {
        double x1 = x - b;
        double y1 = y - b;
        double z1 = z - b;
        double x2 = x + w + b;
        double y2 = y + h + b;
        double z2 = z + d + b;
        drawSide(part, x1, y1, z1, x1, y1, z2, x1, y2, z1, skin, 64, u, v + d, d, h, false, isSolid);
        drawSide(part, x1, y1, z2, x2, y1, z2, x1, y2, z2, skin, 64, u + d, v + d, w, h, false, isSolid);
        drawSide(part, x2, y1, z2, x2, y1, z1, x2, y2, z2, skin, 64, u + d + w, v + d, d, h, false, isSolid);
        drawSide(part, x2, y1, z1, x1, y1, z1, x2, y2, z1, skin, 64, u + 2 * d + w, v + d, w, h, false, isSolid);
        drawSide(part, x1, y1, z1, x2, y1, z1, x1, y1, z2, skin, 64, u + d, v, w, d, false, isSolid);
        drawSide(part, x1, y2, z1, x2, y2, z1, x1, y2, z2, skin, 64, u + d + w, v, w, d, true, isSolid);
    }

    /**
     * It hangs the wrong way round: the front of its box is what others see from behind
     */
    private void drawCape(boolean isSolid) {
        int s = capeScale;
        double x1 = -5;
        double x2 = 5;
        double y1 = 8;
        double y2 = 24;
        double z1 = -3.1;
        double z2 = -2.1;
        drawSide(CAPE, x2, y1, z1, x1, y1, z1, x2, y2, z1, cape, capeWidth, s, s, 10 * s, 16 * s, false, isSolid);
        drawSide(CAPE, x1, y1, z2, x2, y1, z2, x1, y2, z2, cape, capeWidth, 12 * s, s, 10 * s, 16 * s, false, isSolid);
        drawSide(CAPE, x2, y1, z2, x2, y1, z1, x2, y2, z2, cape, capeWidth, 0, s, s, 16 * s, false, isSolid);
        drawSide(CAPE, x1, y1, z1, x1, y1, z2, x1, y2, z1, cape, capeWidth, 11 * s, s, s, 16 * s, false, isSolid);
        drawSide(CAPE, x1, y1, z1, x2, y1, z1, x1, y1, z2, cape, capeWidth, s, 0, 10 * s, s, false, isSolid);
        drawSide(CAPE, x1, y2, z1, x2, y2, z1, x1, y2, z2, cape, capeWidth, 11 * s, 0, 10 * s, s, true, isSolid);
    }

    /**
     * Goes through the pixels of the picture and looks up which one of the texture is there.
     *
     * @param isFlipped the texture is seen from behind, like at the bottom of each box
     */
    private void drawSide(int part, double ox, double oy, double oz, double ux, double uy, double uz, double vx,
        double vy, double vz, int[] texture, int textureWidth, int u, int v, int w, int h, boolean isFlipped,
        boolean isSolid) {
        double[] o = turn(part, ox, oy, oz);
        double[] a = turn(part, ux, uy, uz);
        double[] b = turn(part, vx, vy, vz);
        double ax = a[0] - o[0];
        double ay = a[1] - o[1];
        double bx = b[0] - o[0];
        double by = b[1] - o[1];
        double size = ax * by - ay * bx;
        // turned away, or seen exactly from the side
        if (isFlipped ? size > -1e-6 : size < 1e-6) {
            return;
        }
        double az = a[2] - o[2];
        double bz = b[2] - o[2];

        int left = (int) Math.max(0, Math.floor(o[0] + Math.min(0, ax) + Math.min(0, bx)));
        int right = (int) Math.min(width - 1, Math.ceil(o[0] + Math.max(0, ax) + Math.max(0, bx)));
        int top = (int) Math.max(0, Math.floor(o[1] + Math.min(0, ay) + Math.min(0, by)));
        int bottom = (int) Math.min(height - 1, Math.ceil(o[1] + Math.max(0, ay) + Math.max(0, by)));
        double light = isNight ? 0.22 : getLight(ax, ay, az, bx, by, bz, isFlipped);

        for (int y = top; y <= bottom; y++) {
            for (int x = left; x <= right; x++) {
                double px = x + 0.5 - o[0];
                double py = y + 0.5 - o[1];
                double s = (px * by - py * bx) / size;
                double t = (py * ax - px * ay) / size;
                if (s < 0 || t < 0 || s >= 1 || t >= 1) {
                    continue;
                }
                int place = (v + (int) (t * h)) * textureWidth + u + (int) (s * w);
                int colour = texture[place];
                int alpha = colour >>> 24;
                // the inner layer of a skin is never see-through in the game, but empty pixels are easier to find here
                if (alpha == 0 || (alpha == 255) != isSolid) {
                    continue;
                }
                float depth = (float) (o[2] + s * az + t * bz);
                int i = y * width + x;
                if (depth < depths[i]) {
                    continue;
                }
                int shown = texture == skin && glowing.contains(colour) ? colour : shade(colour, light);
                depths[i] = depth;
                pixels[i] = isSolid ? shown : blend(shown, pixels[i]);
                places[i] = texture == skin ? place : -1;
            }
        }
    }

    /**
     * From the model to the picture. The third number is how near it is.
     */
    private double[] turn(int part, double x, double y, double z) {
        double[] p = bend(part, x, y, z);
        if (animation == Animation.CROUCHING) {
            if (part == HEAD || part == RIGHT_ARM || part == LEFT_ARM || part == CAPE) {
                // they hang on the body, which leans forward
                double[] joint = JOINTS[part];
                double[] moved = bend(BODY, joint[0], joint[1], joint[2]);
                p[0] += moved[0] - joint[0];
                p[1] += moved[1] - joint[1];
                p[2] += moved[2] - joint[2];
            }
        }
        p[1] -= 16 + lift;

        double cos = Math.cos(yaw);
        double sin = Math.sin(yaw);
        double rx = p[0] * cos + p[2] * sin;
        double rz = p[2] * cos - p[0] * sin;
        cos = Math.cos(pitch);
        sin = Math.sin(pitch);
        double ry = p[1] * cos + rz * sin;
        rz = rz * cos - p[1] * sin;

        // 40 high leaves space for a jump and a lifted arm
        double scale = Math.min(width / 24.0, height / 40.0);
        return new double[] { width / 2.0 + rx * scale, height / 2.0 + ry * scale, rz };
    }

    private double[] bend(int part, double x, double y, double z) {
        double[] angle = angles[part];
        double[] joint = JOINTS[part];
        x -= joint[0];
        y -= joint[1];
        z -= joint[2];

        double cos = Math.cos(angle[2]);
        double sin = Math.sin(angle[2]);
        double nx = x * cos - y * sin;
        double ny = y * cos + x * sin;
        x = nx;
        y = ny;

        cos = Math.cos(angle[1]);
        sin = Math.sin(angle[1]);
        nx = x * cos + z * sin;
        double nz = z * cos - x * sin;
        x = nx;
        z = nz;

        // forward means that what hangs down comes to the viewer
        cos = Math.cos(angle[0]);
        sin = Math.sin(angle[0]);
        ny = y * cos - z * sin;
        nz = z * cos + y * sin;
        return new double[] { x + joint[0], ny + joint[1], nz + joint[2] };
    }

    /**
     * It comes from the top left, in front of the player
     */
    private static double getLight(double ax, double ay, double az, double bx, double by, double bz,
        boolean isFlipped) {
        // in the picture's directions, but the depth isn't scaled like the rest, so it is only an estimate
        double scale = Math.max(1, Math.sqrt(Math.max(ax * ax + ay * ay, bx * bx + by * by)) / 8);
        double nx = ay * bz * scale - az * scale * by;
        double ny = az * scale * bx - ax * bz * scale;
        double nz = ax * by - ay * bx;
        double length = Math.sqrt(nx * nx + ny * ny + nz * nz) * (isFlipped ? -1 : 1);
        double amount = (nx * 0.35 - ny * -0.6 + nz * 0.7) / length;
        return 0.6 + 0.4 * Math.max(0, Math.min(1, amount));
    }

    private static int shade(int colour, double light) {
        return (colour & 0xFF000000) | (int) ((colour >> 16 & 255) * light) << 16
            | (int) ((colour >> 8 & 255) * light) << 8 | (int) ((colour & 255) * light);
    }

    private static int blend(int top, int below) {
        int a = top >>> 24;
        int belowA = below >>> 24;
        int all = a + belowA * (255 - a) / 255;
        if (all == 0) {
            return 0;
        }
        int result = all << 24;
        for (int shift = 0; shift <= 16; shift += 8) {
            int mixed = ((top >> shift & 255) * a + (below >> shift & 255) * belowA * (255 - a) / 255) / all;
            result |= Math.min(255, mixed) << shift;
        }
        return result;
    }

    /**
     * A small standing player for lists
     */
    public static BufferedImage drawPreview(BufferedImage skin, boolean isSlim, int width, int height) {
        SkinModel model = new SkinModel();
        model.isSlim = isSlim;
        model.setSkin(SkinImage.toModern(skin), Collections.emptySet());
        return model.draw(width, height);
    }
}
