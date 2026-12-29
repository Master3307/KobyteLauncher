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

import java.awt.Point;
import java.awt.image.BufferedImage;
import java.util.ArrayDeque;
import java.util.Deque;

/**
 * A skin while it is painted, with the way back. Pixels that the game doesn't show can't be painted, because mods
 * keep their own data there, see {@link SkinEffects}.
 */
public class SkinPainting {
    private static final int SIZE = 64;

    /**
     * The boxes on a skin: u, v, width, height, depth. The first six are the inner layer.
     */
    private static final int[][] BOXES = {
        { 0, 0, 8, 8, 8 }, { 16, 16, 8, 12, 4 }, { 40, 16, 4, 12, 4 }, { 32, 48, 4, 12, 4 }, { 0, 16, 4, 12, 4 },
        { 16, 48, 4, 12, 4 },
        { 32, 0, 8, 8, 8 }, { 16, 32, 8, 12, 4 }, { 40, 32, 4, 12, 4 }, { 48, 48, 4, 12, 4 }, { 0, 32, 4, 12, 4 },
        { 0, 48, 4, 12, 4 },
    };

    private final BufferedImage image;

    /**
     * For each pixel the number of its box, from 1. 0 is unused.
     */
    private final int[] boxes = new int[SIZE * SIZE];
    private final Deque<int[]> past = new ArrayDeque<>();
    private final Deque<int[]> future = new ArrayDeque<>();

    /**
     * @param image 64x64, is changed
     */
    public SkinPainting(BufferedImage image, boolean isSlim) {
        this.image = image;
        setSlim(isSlim);
    }

    public BufferedImage getImage() {
        return image;
    }

    public void setSlim(boolean isSlim) {
        java.util.Arrays.fill(boxes, 0);
        for (int i = 0; i < BOXES.length; i++) {
            int[] box = BOXES[i];
            boolean isArm = i % 6 == 2 || i % 6 == 3;
            int w = isArm && isSlim ? 3 : box[2];
            int d = box[4];
            mark(i + 1, box[0] + d, box[1], 2 * w, d);
            mark(i + 1, box[0], box[1] + d, 2 * w + 2 * d, box[3]);
        }
    }

    private void mark(int box, int x, int y, int width, int height) {
        for (int i = 0; i < width * height; i++) {
            boxes[(y + i / width) * SIZE + x + i % width] = box;
        }
    }

    public boolean isUsed(int x, int y) {
        return x >= 0 && y >= 0 && x < SIZE && y < SIZE && boxes[y * SIZE + x] != 0;
    }

    /**
     * Call it before each change that should be undone in one step
     */
    public void begin() {
        past.push(getPixels());
        future.clear();
        if (past.size() > 200) {
            past.removeLast();
        }
    }

    public void undo() {
        step(past, future);
    }

    public void redo() {
        step(future, past);
    }

    private void step(Deque<int[]> from, Deque<int[]> to) {
        if (!from.isEmpty()) {
            to.push(getPixels());
            image.setRGB(0, 0, SIZE, SIZE, from.pop(), 0, SIZE);
        }
    }

    public boolean canUndo() {
        return !past.isEmpty();
    }

    public boolean canRedo() {
        return !future.isEmpty();
    }

    private int[] getPixels() {
        return image.getRGB(0, 0, SIZE, SIZE, null, 0, SIZE);
    }

    public void setPixel(int x, int y, int colour) {
        if (isUsed(x, y)) {
            image.setRGB(x, y, colour);
        }
    }

    /**
     * Without gaps, also when the mouse was faster than its events
     */
    public void drawLine(Point from, Point to, int colour) {
        int steps = Math.max(1, Math.max(Math.abs(to.x - from.x), Math.abs(to.y - from.y)));
        for (int i = 0; i <= steps; i++) {
            setPixel(from.x + Math.round((to.x - from.x) * i / (float) steps),
                from.y + Math.round((to.y - from.y) * i / (float) steps), colour);
        }
    }

    /**
     * Changes everything of the same colour around it, on the same part of the body
     */
    public void fill(int x, int y, int colour) {
        if (!isUsed(x, y) || image.getRGB(x, y) == colour) {
            return;
        }
        int old = image.getRGB(x, y);
        int box = boxes[y * SIZE + x];
        Deque<Point> next = new ArrayDeque<>();
        next.push(new Point(x, y));
        while (!next.isEmpty()) {
            Point p = next.pop();
            if (isUsed(p.x, p.y) && boxes[p.y * SIZE + p.x] == box && image.getRGB(p.x, p.y) == old) {
                image.setRGB(p.x, p.y, colour);
                next.push(new Point(p.x + 1, p.y));
                next.push(new Point(p.x - 1, p.y));
                next.push(new Point(p.x, p.y + 1));
                next.push(new Point(p.x, p.y - 1));
            }
        }
    }
}
