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

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.FlowLayout;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JPanel;
import javax.swing.UIManager;

import com.atlauncher.constants.Constants;
import com.atlauncher.evnt.listener.ThemeListener;
import com.atlauncher.evnt.manager.ThemeManager;
import com.atlauncher.managers.LogManager;
import com.atlauncher.themes.Cube;
import com.atlauncher.utils.OS;
import com.formdev.flatlaf.FlatClientProperties;

public abstract class BottomBar extends JPanel implements ThemeListener {
    private static final long serialVersionUID = -7488195680365431776L;

    private final JButton websiteIcon = new SMButton(Cube.getIcon(32), Constants.LAUNCHER_NAME);
    public final JButton githubIcon = new SMButton("/assets/image/social/github.png", "GitHub");
    private final JButton kofiIcon = new SMButton("/assets/image/social/kofi.png", "Ko-fi");

    protected final JPanel rightSide = new JPanel(new FlowLayout(FlowLayout.RIGHT, 5, 8));

    public BottomBar() {
        super(new BorderLayout());
        this.putClientProperty(FlatClientProperties.STYLE, "background: $Navigation.background");
        this.setPreferredSize(new Dimension(0, 50));

        this.rightSide.setOpaque(false);
        this.add(this.rightSide, BorderLayout.EAST);
        this.setupSocialButtonListeners();
        this.rightSide.add(this.websiteIcon);
        this.rightSide.add(this.githubIcon);
        this.rightSide.add(this.kofiIcon);

        showDivider();
        ThemeManager.addListener(this);
    }

    /**
     * Only some themes have a line above the bar
     */
    private void showDivider() {
        Color line = UIManager.getColor("BottomBar.dividerColor");
        setBorder(line == null ? null : BorderFactory.createMatteBorder(1, 0, 0, 0, line));
    }

    private void setupSocialButtonListeners() {
        websiteIcon.addActionListener(e -> OS.openWebBrowser(Constants.LAUNCHER_HOMEPAGE));
        githubIcon.addActionListener(e -> {
            LogManager.info("Opening Up GitHub Page");
            OS.openWebBrowser(Constants.LAUNCHER_WEBSITE);
        });
        kofiIcon.addActionListener(e -> OS.openWebBrowser(Constants.DONATION_URL));
    }

    @Override
    public void onThemeChange() {
        websiteIcon.setIcon(Cube.getIcon(32));
        showDivider();
    }
}
