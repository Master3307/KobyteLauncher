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
import java.awt.Component;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.event.ComponentAdapter;
import java.awt.event.ComponentEvent;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;

import com.atlauncher.App;
import com.atlauncher.gui.layouts.WrapLayout;
import com.formdev.flatlaf.FlatClientProperties;

/**
 * One pack, instance or server in a list: its picture on the left, beside it the name, a text and the buttons. The
 * colours and the border are the style "card" in ATLauncherLaf.properties.
 */
public class Card extends JPanel {
    public static final int PICTURE_WIDTH = 240;
    public static final int PICTURE_HEIGHT = 120;
    /**
     * At least two lines
     */
    private static final int TEXT_HEIGHT = 34;

    private JComponent picture;
    private JPanel body;
    private JPanel right;
    private Dimension size;

    public Card() {
        super(new BorderLayout(14, 0));
        putClientProperty(FlatClientProperties.STYLE_CLASS, "card");
    }

    /**
     * @param text    may be longer than the card is high, it scrolls then
     * @param buttons made with {@link #buttons}
     */
    protected void fill(JComponent title, JComponent picture, JComponent text, JComponent buttons) {
        removeAll();
        this.picture = picture;
        picture.setPreferredSize(new Dimension(picture.getPreferredSize().width, PICTURE_HEIGHT));

        body = new JPanel(new BorderLayout(0, 6));
        body.add(text, BorderLayout.CENTER);
        body.add(buttons, BorderLayout.SOUTH);

        right = new JPanel(new BorderLayout(0, 4));
        // the text decides neither the width nor the height, so that all cards are the same
        size = new Dimension(0, Math.max(PICTURE_HEIGHT,
            title.getPreferredSize().height + 4 + TEXT_HEIGHT + 6 + buttons.getPreferredSize().height));
        right.setPreferredSize(size);
        right.add(title, BorderLayout.NORTH);
        right.add(body, BorderLayout.CENTER);

        add(picture, BorderLayout.WEST);
        add(right, BorderLayout.CENTER);
        for (JComponent part : new JComponent[] {picture, right, body, text}) {
            part.setOpaque(false);
        }
        if (text instanceof JScrollPane) {
            ((JScrollPane) text).getViewport().setOpaque(false);
            ((JComponent) ((JScrollPane) text).getViewport().getView()).setOpaque(false);
        }
    }

    /**
     * Writes where it is from into the line of the name, for lists of several sources
     */
    public void setSource(String source) {
        Component title = ((BorderLayout) right.getLayout()).getLayoutComponent(BorderLayout.NORTH);
        JLabel label = new JLabel(source);
        label.setEnabled(false);
        JPanel row = new JPanel(new BorderLayout(12, 0));
        row.setOpaque(false);
        row.add(title, BorderLayout.CENTER);
        row.add(label, BorderLayout.EAST);
        right.add(row, BorderLayout.NORTH);
    }

    /**
     * Shows only the name, or everything again
     */
    protected void setFolded(boolean isFolded) {
        picture.setVisible(!isFolded);
        body.setVisible(!isFolded);
        right.setPreferredSize(isFolded ? null : size);
    }

    protected static JLabel title(String text) {
        JLabel title = new JLabel(text);
        title.setFont(App.THEME.getBoldFont().deriveFont(16f));
        return title;
    }

    /**
     * A row of buttons that starts at the left. It gets a second line where the window is too narrow.
     */
    protected static JPanel buttons(JComponent... buttons) {
        return buttons(FlowLayout.LEADING, buttons);
    }

    /**
     * Between two buttons, starts a new line: a part that is wider than any window and has no height
     */
    protected static JComponent lineBreak() {
        return (JComponent) Box.createRigidArea(new Dimension(10000, 0));
    }

    /**
     * @param align one of the constants in {@link FlowLayout}
     */
    protected static JPanel buttons(int align, JComponent... buttons) {
        JPanel row = new JPanel(new WrapLayout(align, 6, 4));
        // this layout also puts its gaps around the buttons
        row.setBorder(BorderFactory.createEmptyBorder(-4, -6, -4, -6));
        row.setOpaque(false);
        for (JComponent button : buttons) {
            row.add(button);
        }
        // how many lines it needs depends on its width, which it only knows after it was laid out
        row.addComponentListener(new ComponentAdapter() {
            @Override
            public void componentResized(ComponentEvent e) {
                if (row.getHeight() != row.getPreferredSize().height) {
                    row.revalidate();
                }
            }
        });
        return row;
    }

    /**
     * Small buttons beside the name for what isn't needed so often, see {@link LineIcon}. They stay when the card is
     * folded.
     *
     * @param delete stands a little apart, so that nobody clicks it by accident
     */
    protected static JPanel withIcons(JComponent title, JButton delete, JComponent... icons) {
        JPanel row = new JPanel();
        row.setLayout(new BoxLayout(row, BoxLayout.LINE_AXIS));
        row.add(title);
        row.add(Box.createHorizontalGlue());
        for (JComponent icon : icons) {
            row.add(icon);
            row.add(Box.createHorizontalStrut(4));
        }
        row.add(Box.createHorizontalStrut(10));
        row.add(delete);
        row.setOpaque(false);
        return row;
    }
}
