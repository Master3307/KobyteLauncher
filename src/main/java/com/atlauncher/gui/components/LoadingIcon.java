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

import java.awt.AlphaComposite;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Component;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.geom.Path2D;

import javax.swing.ImageIcon;
import javax.swing.Timer;

import com.atlauncher.themes.Cube;
import com.atlauncher.themes.CubeSurface;

/**
 * Our loading animation: the blocks of the logo fall down, the block in the middle rises and gets its colour, then all
 * fall through the ground and it starts again. The brand page has the same one, so change "falling" in branding/make.mjs
 * together with it.
 * <p>
 * It's drawn instead of a GIF, so it has the theme's colours and is sharp at any scale. It's an ImageIcon only because
 * the code that shows icons expects one.
 */
public class LoadingIcon extends ImageIcon {
    /**
     * Length of one round in seconds
     */
    static final double LOOP = 2.84;
    /**
     * How far the block in the middle rises, with 40 as the edge of a block
     */
    private static final double LIFT = 22;
    /**
     * The width and height of everything that is drawn, in the same unit
     */
    private static final double SPACE = 250;
    /**
     * As a small icon the cube is bigger instead, and falling blocks are cut off at the edges
     */
    private static final double SMALL_SPACE = 175;

    private final int size;

    public LoadingIcon(int size) {
        this.size = size;
    }

    @Override
    public int getIconWidth() {
        return size;
    }

    @Override
    public int getIconHeight() {
        return size;
    }

    @Override
    public synchronized void paintIcon(Component component, Graphics graphics, int x, int y) {
        Graphics2D g = (Graphics2D) graphics.create();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
        g.clipRect(x, y, size, size);
        g.translate(x + size / 2.0, y + size / 2.0);
        double scale = size / (size < 50 ? SMALL_SPACE : SPACE);
        g.scale(scale, scale);
        // the lines in the colour of each side close the gaps between the blocks
        g.setStroke(new BasicStroke(1.5f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));

        double time = System.nanoTime() / 1e9 % LOOP;
        for (int index = 0; index < 8; index++) {
            paintBlock(g, index, time, size >= 50 && CubeSurface.isOn(), scale);
        }
        g.dispose();

        // each picture asks for the next one, so nothing runs while it can't be seen
        if (component != null) {
            Timer next = new Timer(40, e -> component.repaint(x, y, size, size));
            next.setRepeats(false);
            next.start();
        }
    }

    private static void paintBlock(Graphics2D g, int index, double time, boolean isDetailed, double scale) {
        boolean isMiddle = index == 7;
        double rise = isMiddle ? getRise(time) : 0;
        double centreX = ((index & 1) - (index >> 1 & 1)) * 34.64;
        double centreY = ((index & 1) + (index >> 1 & 1)) * 20 - (index >> 2) * 40 + getY(index, time) - LIFT * rise;

        g.setComposite(AlphaComposite.SrcOver.derive((float) getOpacity(index, time)));
        for (int side = 0; side < 3; side++) {
            Color grey = shade(Cube.getCubes(), side, false);
            Color colour = isMiddle ? mix(grey, shade(Cube.getBlock(), side, true), rise) : grey;
            Path2D path = getSide(side, centreX, centreY);
            g.setColor(colour);
            g.fill(path);
            g.draw(path);
        }
        if (isMiddle && isDetailed) {
            // comes while it rises, after the colour
            CubeSurface.paint(g, centreX, centreY, 1, scale, Cube.getBlock(), rise * rise * getOpacity(index, time));
        }
    }

    /**
     * How far a block is below its place in the cube. Above it, this is negative.
     */
    static double getY(int index, double time) {
        double in = getFallIn(index, time);
        double out = getFallOut(index, time);
        return -80 * (1 - in * in) + 90 * out * out;
    }

    static double getOpacity(int index, double time) {
        return Math.min(1, getFallIn(index, time) * 3) * (1 - getFallOut(index, time));
    }

    private static double getFallIn(int index, double time) {
        return clamp((time - index * 0.07) / 0.4);
    }

    private static double getFallOut(int index, double time) {
        return clamp((time - 2 - index * 0.05) / 0.4);
    }

    /**
     * 0 while the block in the middle is a grey one, 1 when it's all the way up
     */
    static double getRise(double time) {
        double t = clamp((time - 0.98) / 0.5);
        return t * t * (3 - 2 * t);
    }

    private static double clamp(double value) {
        return Math.max(0, Math.min(1, value));
    }

    /**
     * The top, the left or the right side of a block
     */
    private static Path2D getSide(int side, double x, double y) {
        double[][] corners = side == 0
            ? new double[][] { { 0, -40 }, { 34.64, -20 }, { 0, 0 }, { -34.64, -20 } }
            : side == 1 ? new double[][] { { -34.64, -20 }, { 0, 0 }, { 0, 40 }, { -34.64, 20 } }
            : new double[][] { { 34.64, -20 }, { 0, 0 }, { 0, 40 }, { 34.64, 20 } };

        Path2D path = new Path2D.Double();
        path.moveTo(x + corners[0][0], y + corners[0][1]);
        for (int i = 1; i < corners.length; i++) {
            path.lineTo(x + corners[i][0], y + corners[i][1]);
        }
        path.closePath();
        return path;
    }

    /**
     * The colour of a side, with the same steps as in the logo. The block's top is lighter than its colour, the cubes'
     * colour is their top.
     */
    private static Color shade(Color colour, int side, boolean isBlock) {
        if (isBlock) {
            return side == 0 ? mix(colour, Color.WHITE, 0.3) : side == 1 ? colour : mix(colour, Color.BLACK, 0.31);
        }
        return side == 0 ? colour : mix(colour, Color.BLACK, side == 1 ? 0.3 : 0.52);
    }

    private static Color mix(Color from, Color to, double part) {
        return new Color((int) Math.round(from.getRed() + (to.getRed() - from.getRed()) * part),
            (int) Math.round(from.getGreen() + (to.getGreen() - from.getGreen()) * part),
            (int) Math.round(from.getBlue() + (to.getBlue() - from.getBlue()) * part));
    }
}
