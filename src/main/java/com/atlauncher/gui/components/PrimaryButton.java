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

import javax.swing.JButton;

import com.formdev.flatlaf.FlatClientProperties;

/**
 * The button most people came for, like Install or Save, in the colour of the logo's block. Its style is in
 * ATLauncherLaf.properties. One of them on a card or page is enough, or none of them stands out.
 */
public class PrimaryButton extends JButton {
    public static final String STYLE_CLASS = "primary";

    public PrimaryButton(String text) {
        super(text);
        putClientProperty(FlatClientProperties.STYLE_CLASS, STYLE_CLASS);
    }
}
