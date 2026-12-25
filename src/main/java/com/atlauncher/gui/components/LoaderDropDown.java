/*
 * Kobyte Launcher, a fork of ATLauncher - https://github.com/Master3307/KobyteLauncher
 * Copyright (C) 2026 Kobyte Launcher contributors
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

import java.awt.Component;
import java.awt.Dimension;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Image;
import java.awt.RenderingHints;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;

import javax.annotation.Nullable;
import javax.swing.DefaultListCellRenderer;
import javax.swing.Icon;
import javax.swing.JComboBox;
import javax.swing.JList;

import org.mini2Dx.gettext.GetText;

import com.atlauncher.builders.HTMLBuilder;
import com.atlauncher.data.minecraft.loaders.LoaderType;
import com.atlauncher.gui.MinecraftIcon;
import com.atlauncher.utils.ComboItem;
import com.atlauncher.utils.Utils;

/**
 * Chooses a mod loader, or none, by name and logo. Which ones there are depends on the Minecraft version.
 */
public class LoaderDropDown extends JComboBox<ComboItem<LoaderType>> {
    private static final Map<LoaderType, Icon> LOGOS = new EnumMap<>(LoaderType.class);

    private final Set<LoaderType> offered = EnumSet.noneOf(LoaderType.class);
    private final Consumer<LoaderType> onChoose;
    /**
     * Set while the program changes the list, which isn't the user's choice
     */
    private boolean isChanging;

    /**
     * @param onChoose gets null for none
     */
    public LoaderDropDown(Consumer<LoaderType> onChoose) {
        this.onChoose = onChoose;
        setRenderer(new Renderer());
        fill(null);
        addActionListener(e -> {
            if (!isChanging) {
                onChoose.accept(getLoader());
            }
        });
    }

    public static Icon getLogo(LoaderType loader) {
        return LOGOS.computeIfAbsent(loader, Logo::new);
    }

    @Nullable
    public LoaderType getLoader() {
        ComboItem<?> item = (ComboItem<?>) getSelectedItem();
        return item == null ? null : (LoaderType) item.getValue();
    }

    public void setLoader(@Nullable LoaderType loader) {
        isChanging = true;
        setSelectedIndex(0);
        for (int i = 0; i < getItemCount(); i++) {
            if (getItemAt(i).getValue() == loader) {
                setSelectedIndex(i);
            }
        }
        isChanging = false;
    }

    /**
     * Adds a loader to the list or takes it out. If it was the chosen one, it becomes none.
     */
    public void setOffered(LoaderType loader, boolean isOffered) {
        if (isOffered ? !offered.add(loader) : !offered.remove(loader)) {
            return;
        }
        LoaderType chosen = getLoader();
        fill(chosen);
        if (chosen != getLoader()) {
            onChoose.accept(null);
        }
    }

    private void fill(@Nullable LoaderType chosen) {
        isChanging = true;
        removeAllItems();
        addItem(new ComboItem<>(null, GetText.tr("None")));
        for (LoaderType loader : offered) {
            addItem(new ComboItem<>(loader, loader.toString()));
        }
        setLoader(chosen);
    }

    /**
     * Doesn't change with the list, and has space for every name
     */
    @Override
    public Dimension getPreferredSize() {
        return new Dimension(200, super.getPreferredSize().height);
    }

    private class Renderer extends DefaultListCellRenderer {
        @Override
        public Component getListCellRendererComponent(JList<?> list, Object value, int index, boolean isSelected,
            boolean cellHasFocus) {
            super.getListCellRendererComponent(list, value, index, isSelected, cellHasFocus);
            LoaderType loader = value == null ? null : (LoaderType) ((ComboItem<?>) value).getValue();
            setIcon(loader == null ? MinecraftIcon.GRASS : getLogo(loader));
            setIconTextGap(8);
            // #. {0} is the name of the loader
            setToolTipText(loader != LoaderType.PAPER && loader != LoaderType.PURPUR ? null
                : new HTMLBuilder().text(GetText.tr(
                    "{0} is a loader for servers that allow you to install and run plugins.<br/>You can't run mods with the {0} loader and can only be used on servers.",
                    loader)).center().build());
            return this;
        }
    }

    /**
     * The files are three times as large, for screens with a high resolution
     */
    private static class Logo implements Icon {
        private static final int SIZE = 16;
        private final Image image;

        private Logo(LoaderType loader) {
            image = Utils.getIconImage("/assets/image/loaders/" + loader.name().toLowerCase(Locale.ENGLISH) + ".png")
                .getImage();
        }

        @Override
        public void paintIcon(Component c, Graphics g, int x, int y) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
            g2.drawImage(image, x, y, SIZE, SIZE, null);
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
    }
}
