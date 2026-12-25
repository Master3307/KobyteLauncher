/*
 * ATLauncher - https://github.com/ATLauncher/ATLauncher
 * Copyright (C) 2013-2022 ATLauncher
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

import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Image;
import java.awt.RenderingHints;
import java.util.concurrent.Callable;

import javax.annotation.Nonnull;
import javax.swing.JPanel;
import javax.swing.SwingUtilities;

import com.atlauncher.App;
import com.atlauncher.managers.LogManager;

public final class ImagePanel extends JPanel {
    private static final Cursor HAND = new Cursor(Cursor.HAND_CURSOR);
    private static final int DEFAULT_WIDTH = Card.PICTURE_WIDTH, DEFAULT_HEIGHT = Card.PICTURE_HEIGHT;

    private Callable<Image> imageToLoad;
    private volatile Image image;

    /**
     * @param imageToLoad Deferred image loading
     */
    public ImagePanel(@Nonnull Callable<Image> imageToLoad) {
        this.setCursor(HAND);
        setPreferredSize(new Dimension(DEFAULT_WIDTH, DEFAULT_HEIGHT));

        this.imageToLoad = imageToLoad;
        load();
    }

    private void load() {
        Image before = image;
        // Rebuilding the instances tab can create hundreds of cards at once.
        App.TASKPOOL.execute(() -> {
            try {
                Image loaded = imageToLoad.call();
                SwingUtilities.invokeLater(() -> {
                    if (image == before) {
                        setImage(loaded);
                    }
                });
            } catch (Exception e) {
                LogManager.error(e.getMessage());
            }
        });
    }

    /** The default picture has the colours of the theme. */
    @Override
    public void updateUI() {
        super.updateUI();
        // the first call comes before there is anything to load
        if (imageToLoad != null) {
            load();
        }
    }

    public void setImage(@Nonnull Image img) {
        this.image = img;

        this.setPreferredSize(
            new Dimension(
                Math.min(image.getWidth(null), DEFAULT_WIDTH),
                Math.min(image.getHeight(null), DEFAULT_HEIGHT)
            )
        );

        // Repaint on the event thread
        SwingUtilities.invokeLater(this::repaint);
    }

    @Override
    public void paintComponent(Graphics g) {
        super.paintComponent(g);
        if (image != null) {
            Graphics2D g2 = (Graphics2D) g;
            g2.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
            g2.drawImage(this.image, 0, (this.getHeight() - DEFAULT_HEIGHT) / 2, DEFAULT_WIDTH, DEFAULT_HEIGHT, null);
        }
    }
}
