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

import javax.swing.BorderFactory;
import javax.swing.BoxLayout;
import javax.swing.JComponent;
import javax.swing.JPanel;
import javax.swing.JScrollPane;

import com.atlauncher.utils.Utils;

/**
 * What the pages made of sections have in common: their parts are below each other, start at the top and don't get
 * wider than is easy to read. Each section starts with a {@link SectionHeader}.
 */
public class Page extends JPanel {
    /**
     * On a wide window the buttons on the right would otherwise be far away from their texts
     */
    public static final int MAX_WIDTH = 1000;

    public Page() {
        setLayout(new BoxLayout(this, BoxLayout.PAGE_AXIS));
        setAlignmentY(TOP_ALIGNMENT);
    }

    @Override
    public Dimension getMaximumSize() {
        return new Dimension(MAX_WIDTH, getPreferredSize().height);
    }

    /**
     * For lists that aren't a page: they would otherwise be in the middle while they are short
     */
    public static JPanel atTop(JComponent list) {
        JPanel space = new JPanel(new BorderLayout());
        space.setBorder(BorderFactory.createEmptyBorder(0, 12, 8, 12));
        space.add(list, BorderLayout.NORTH);
        return space;
    }

    /**
     * What to add to the tab
     */
    public JScrollPane inScroller() {
        // this layout respects the maximum size, the scroll pane itself doesn't
        JPanel space = new JPanel();
        space.setLayout(new BoxLayout(space, BoxLayout.LINE_AXIS));
        // together with the edge of the headings and rows, as far in as the lists on other pages
        space.setBorder(BorderFactory.createEmptyBorder(0, 7, 8, 7));
        space.add(this);

        JScrollPane scroller = Utils.wrapInVerticalScroller(space, 16);
        scroller.setBorder(BorderFactory.createEmptyBorder());
        return scroller;
    }
}
