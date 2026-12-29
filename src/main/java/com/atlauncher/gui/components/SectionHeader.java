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

import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.Font;

import javax.swing.BorderFactory;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JSeparator;

import com.atlauncher.App;
import com.atlauncher.constants.UIConstants;

/**
 * The heading of a part of a page, with a line below it. For pages whose parts are stacked in a BoxLayout.
 */
public class SectionHeader extends JPanel {
    public SectionHeader(String text) {
        super(new BorderLayout());
        setBorder(BorderFactory.createEmptyBorder(UIConstants.SPACING_XLARGE, 0, UIConstants.SPACING_LARGE, 0));

        JLabel label = new JLabel(text);
        // names of instances can have letters our font has not, see ATLauncherLaf.useBaseFont
        Font font = App.THEME.getTitleFont();
        label.setFont(font.canDisplayUpTo(text) < 0 ? font : App.THEME.getNormalFont().deriveFont(font.getSize2D()));
        label.setBorder(BorderFactory.createEmptyBorder(0, UIConstants.SPACING_LARGE, 0, 0));
        add(label, BorderLayout.CENTER);
        add(new JSeparator(), BorderLayout.SOUTH);
    }

    /**
     * As wide as the page, but never higher than needed
     */
    @Override
    public Dimension getMaximumSize() {
        return new Dimension(Integer.MAX_VALUE, getPreferredSize().height);
    }
}
