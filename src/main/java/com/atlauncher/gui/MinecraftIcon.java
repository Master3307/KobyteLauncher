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
package com.atlauncher.gui;

import java.awt.Component;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Image;
import java.awt.RenderingHints;
import java.io.IOException;
import java.nio.file.Path;

import javax.imageio.ImageIO;
import javax.swing.Icon;
import javax.swing.SwingUtilities;

import com.atlauncher.App;
import com.atlauncher.FileSystem;
import com.atlauncher.constants.Constants;
import com.atlauncher.data.minecraft.VersionManifestVersionType;
import com.atlauncher.managers.LogManager;
import com.atlauncher.network.Download;

/**
 * The icons Minecraft's window had over the years. They are Mojang's, so they aren't part of the launcher: they come
 * from Mojang's server like all files of the game, into the same folder, where the game uses them too.
 */
@SuppressWarnings("ImmutableEnumChecker") // the pictures come from the internet, so later
public enum MinecraftIcon implements Icon {
    /**
     * The grass block of the time before 1.0, which isn't among the game's files
     */
    CLASSIC(null),
    CRAFTING_TABLE("92750c5f93c312ba9ab413d546f32190c56d6f1f"),
    GRASS("af96f55a90eaf11b327f1b5f8834a051027dc506"),
    DIRT("26ad18d9f4ef0a71255459b5f01b738b81dbc7dc");

    private static final int SIZE = 16;

    private final String hash;
    private Image image;
    private boolean asked;

    MinecraftIcon(String hash) {
        this.hash = hash;
    }

    /**
     * @param releaseTime as in Mojang's list of versions, so its texts are in the order of time
     */
    public static MinecraftIcon of(VersionManifestVersionType type, String releaseTime) {
        if (type == VersionManifestVersionType.OLD_ALPHA || type == VersionManifestVersionType.OLD_BETA) {
            return CLASSIC;
        }
        boolean isRelease = type == VersionManifestVersionType.RELEASE;
        if (!isRelease && releaseTime.compareTo("2023-03-14T13") > 0) { // the first after 1.19.4
            return DIRT;
        }
        // 1.9 brought the new one, and 1.8.9 came out after 1.9's first snapshots
        return releaseTime.compareTo(isRelease ? "2016-02-29" : "2015-07-29") < 0 ? CRAFTING_TABLE : GRASS;
    }

    /**
     * Loads the picture when it is first seen. Until then, and without internet, its place stays empty.
     */
    @Override
    public void paintIcon(Component c, Graphics g, int x, int y) {
        if (!asked) {
            asked = true;
            Component window = SwingUtilities.getRoot(c);
            Thread thread = new Thread(() -> load(window), "minecraft-icon");
            thread.setDaemon(true);
            thread.start();
        }
        if (image != null) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
            g2.drawImage(image, x, y, SIZE, SIZE, null);
            g2.dispose();
        }
    }

    private void load(Component window) {
        try {
            Image loaded;
            if (hash == null) {
                loaded = ImageIO.read(App.class.getResource("/assets/image/old-minecraft-icon.png"));
            } else {
                String name = hash.substring(0, 2) + "/" + hash;
                Path file = FileSystem.RESOURCES_OBJECTS.resolve(name);
                Download download = Download.build().setUrl(Constants.MINECRAFT_RESOURCES + "/" + name)
                    .downloadTo(file).hash(hash);
                if (download.needToDownload()) {
                    download.downloadFile();
                }
                loaded = ImageIO.read(file.toFile());
            }
            SwingUtilities.invokeLater(() -> {
                image = loaded;
                if (window != null) {
                    window.repaint();
                }
            });
        } catch (IOException e) {
            LogManager.debug("No icon for Minecraft: " + e.getMessage());
        }
    }

    @Override
    public int getIconWidth() {
        return SIZE;
    }

    @Override
    public int getIconHeight() {
        return SIZE;
    }
}
