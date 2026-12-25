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
package com.atlauncher.gui.tabs.tools;

import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.GridBagLayout;
import java.nio.file.Path;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.function.Consumer;
import java.util.function.Supplier;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.SwingUtilities;

import com.atlauncher.App;
import com.atlauncher.gui.components.TextLines;
import com.atlauncher.utils.Storage;
import com.google.common.util.concurrent.ThreadFactoryBuilder;

/**
 * One row on the Tools page: what the tool is called and does on the left, its button on the right.
 */
public abstract class AbstractToolPanel extends JPanel {
    /**
     * Buttons this wide or wider, so that the ones below each other line up
     */
    private static final int BUTTON_WIDTH = 150;

    private static final ExecutorService BACKGROUND = Executors.newSingleThreadExecutor(
        new ThreadFactoryBuilder().setNameFormat("tools-%d").setDaemon(true).build());

    /**
     * Next to each other on the right. What is added here stands left of the button.
     */
    protected final JPanel OPTIONS_PANEL = new JPanel();
    protected final JButton LAUNCH_BUTTON;

    private final TextLines descriptionLines = new TextLines();

    /**
     * @param button what happens on a click, like "Clear Logs"
     */
    public AbstractToolPanel(String title, String description, String button) {
        super(new BorderLayout(20, 0));
        setBorder(BorderFactory.createEmptyBorder(8, 5, 8, 5));

        JLabel titleLabel = new JLabel(title);
        titleLabel.setFont(App.THEME.getBoldFont().deriveFont(14f));

        JPanel text = new JPanel(new BorderLayout(0, 2));
        text.add(titleLabel, BorderLayout.NORTH);
        setDescription(description);
        text.add(descriptionLines, BorderLayout.CENTER);
        add(text, BorderLayout.CENTER);

        LAUNCH_BUTTON = new JButton(button);
        Dimension size = LAUNCH_BUTTON.getPreferredSize();
        LAUNCH_BUTTON.setPreferredSize(new Dimension(Math.max(size.width, BUTTON_WIDTH), size.height));

        // this layout puts them into the middle of the row's height
        JPanel buttons = new JPanel(new GridBagLayout());
        buttons.add(OPTIONS_PANEL);
        buttons.add(LAUNCH_BUTTON);
        add(buttons, BorderLayout.EAST);
    }

    protected final void setDescription(String description) {
        descriptionLines.setText(description, 100);
    }

    /**
     * Shows how much space these folders take, left of the button.
     *
     * @return gets the size again, for after the click
     */
    protected Runnable showSize(Path... folders) {
        JLabel size = new JLabel();
        OPTIONS_PANEL.add(size);
        Runnable update = () -> inBackground(() -> Storage.format(Storage.size(folders)), size::setText);
        update.run();
        return update;
    }

    /**
     * For what takes too long for Swing's thread. One thing after the other, to go easy on slow disks.
     */
    protected static <T> void inBackground(Supplier<T> work, Consumer<T> show) {
        BACKGROUND.execute(() -> {
            T result = work.get();
            SwingUtilities.invokeLater(() -> show.accept(result));
        });
    }
}
