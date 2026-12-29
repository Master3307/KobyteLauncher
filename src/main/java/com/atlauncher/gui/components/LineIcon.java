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

import java.awt.BasicStroke;
import java.awt.Component;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Insets;
import java.awt.RenderingHints;
import java.awt.Shape;
import java.awt.geom.AffineTransform;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Line2D;
import java.awt.geom.Path2D;

import javax.swing.AbstractButton;
import javax.swing.Icon;
import javax.swing.UIManager;

/**
 * Simple drawings for buttons that everybody knows without a word. They are lines in the colour of the button's text,
 * so that they fit every theme.
 */
public enum LineIcon implements Icon {
    CHECK(path(2.5, 8.5, 6.25, 12.25, 13.5, 4)),
    CLOSE(path(3, 3, 13, 13), path(13, 3, 3, 13)),
    WARNING(path(8, 1.75, 15, 14.25, 1, 14.25, 8, 1.75), path(8, 6, 8, 9.75), path(8, 11.9, 8, 12)),
    ADD(path(1.5, 1.5, 14.5, 1.5, 14.5, 14.5, 1.5, 14.5, 1.5, 1.5), path(8, 4.75, 8, 11.25), path(4.75, 8, 11.25, 8)),
    PLUS(path(8, 2.5, 8, 13.5), path(2.5, 8, 13.5, 8)),
    IMPORT(path(8, 1.5, 8, 10), path(4.5, 6.5, 8, 10, 11.5, 6.5), path(1.5, 10, 1.5, 14.5, 14.5, 14.5, 14.5, 10)),
    SEARCH(new Ellipse2D.Double(1.5, 1.5, 9.5, 9.5), path(9.9, 9.9, 14.5, 14.5)),
    FOLDER(path(1.5, 13, 1.5, 3, 6, 3, 7.5, 5, 14.5, 5, 14.5, 13, 1.5, 13)),
    SETTINGS(gear(), new Ellipse2D.Double(5.75, 5.75, 4.5, 4.5)),
    DELETE(path(2, 4, 14, 4), path(6, 4, 6, 1.75, 10, 1.75, 10, 4), path(3.5, 4, 4.25, 14.25, 11.75, 14.25, 12.5, 4),
        path(6.5, 6.75, 6.75, 11.5), path(9.5, 6.75, 9.25, 11.5)),
    WEBSITE(new Ellipse2D.Double(1.5, 1.5, 13, 13), new Ellipse2D.Double(5, 1.5, 6, 13), path(1.5, 8, 14.5, 8)),
    PULSE(path(0.75, 8.5, 4.25, 8.5, 6.25, 3, 9.5, 13.5, 11.5, 8.5, 15.25, 8.5)),
    HELP(new Ellipse2D.Double(1.5, 1.5, 13, 13), questionMark(), new Line2D.Double(8, 11.4, 8, 11.5));

    private static final int SIZE = 16;

    @SuppressWarnings("ImmutableEnumChecker") // nobody changes them
    private final Shape[] lines;

    LineIcon(Shape... lines) {
        this.lines = lines;
    }

    /**
     * Shows this on the button in place of a text. The theme ATLauncher has the text, like it used to be.
     *
     * @param name what the button does, for the tooltip and for screen readers
     */
    public void putOn(AbstractButton button, String name) {
        button.getAccessibleContext().setAccessibleName(name);
        if (UIManager.getBoolean("Launcher.originalLayout")) {
            button.setIcon(null);
            button.setText(name);
            button.setToolTipText(null);
            button.setMargin(new Insets(2, 14, 2, button instanceof DropDownButton ? 30 : 14));
            return;
        }
        button.setIcon(this);
        button.setText(null);
        button.setToolTipText(name);
        // a drop-down button needs its space for the arrow
        button.setMargin(new Insets(4, 6, 4, button instanceof DropDownButton ? 28 : 6));
    }

    /**
     * The same drawing in another size, with lines that get thicker only a little
     */
    public Icon at(int size) {
        return new Icon() {
            @Override
            public void paintIcon(Component c, Graphics g, int x, int y) {
                paint(c, g, x, y, (double) size / SIZE);
            }

            @Override
            public int getIconWidth() {
                return size;
            }

            @Override
            public int getIconHeight() {
                return size;
            }
        };
    }

    @Override
    public void paintIcon(Component c, Graphics g, int x, int y) {
        paint(c, g, x, y, 1);
    }

    private void paint(Component c, Graphics g, int x, int y, double scale) {
        Graphics2D g2 = (Graphics2D) g.create();
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g2.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
        g2.setStroke(new BasicStroke((float) (1.3 / Math.sqrt(scale)), BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g2.setColor(c.getForeground());
        g2.translate(x, y);
        g2.scale(scale, scale);
        for (Shape line : lines) {
            g2.draw(line);
        }
        g2.dispose();
    }

    @Override
    public int getIconWidth() {
        return SIZE;
    }

    @Override
    public int getIconHeight() {
        return SIZE;
    }

    /**
     * @param points x and y in turns
     */
    private static Shape path(double... points) {
        Path2D path = new Path2D.Double();
        path.moveTo(points[0], points[1]);
        for (int i = 2; i < points.length; i += 2) {
            path.lineTo(points[i], points[i + 1]);
        }
        return path;
    }

    private static Shape gear() {
        int teeth = 8;
        Path2D path = new Path2D.Double();
        for (int i = 0; i < teeth * 4; i++) {
            // two points outside, then two inside
            double radius = i % 4 < 2 ? 7 : 5.2;
            double angle = 2 * Math.PI * (i + (i % 4 == 0 ? 0.25 : i % 4 == 1 ? -0.25 : 0)) / (teeth * 4);
            double x = 8 + radius * Math.cos(angle);
            double y = 8 + radius * Math.sin(angle);
            if (i == 0) {
                path.moveTo(x, y);
            } else {
                path.lineTo(x, y);
            }
        }
        path.closePath();
        return AffineTransform.getRotateInstance(-Math.PI / (teeth * 4), 8, 8).createTransformedShape(path);
    }

    private static Shape questionMark() {
        Path2D path = new Path2D.Double();
        path.moveTo(6, 6.2);
        path.curveTo(6, 3.6, 10, 3.6, 10, 6.2);
        path.curveTo(10, 7.8, 8, 7.8, 8, 9.4);
        return path;
    }
}
