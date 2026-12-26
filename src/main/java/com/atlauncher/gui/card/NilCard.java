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
package com.atlauncher.gui.card;

import java.awt.event.ActionListener;

import javax.annotation.Nonnull;
import javax.annotation.Nullable;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JTextPane;
import javax.swing.SwingUtilities;

import org.mini2Dx.gettext.GetText;

import com.atlauncher.evnt.listener.RelocalizationListener;
import com.atlauncher.evnt.listener.ThemeListener;
import com.atlauncher.evnt.manager.RelocalizationManager;
import com.atlauncher.evnt.manager.ThemeManager;
import com.atlauncher.gui.components.Card;
import com.atlauncher.gui.components.ImagePanel;
import com.atlauncher.gui.components.LineIcon;
import com.atlauncher.gui.tabs.PacksBrowserTab;
import com.atlauncher.utils.Utils;

/**
 * Class for displaying packs in the Pack Tab.
 */
public class NilCard extends Card implements RelocalizationListener, ThemeListener {
    private final JLabel title = title(GetText.tr("Nothing To Show"));
    private final JPanel row = buttons();
    private final JTextPane errorMessage = new JTextPane();

    public NilCard(@Nonnull String message) {
        this(message, null);
    }

    public NilCard(@Nonnull String message, @Nullable Action[] actions) {
        RelocalizationManager.addListener(this);
        ThemeManager.addListener(this);

        this.errorMessage.setContentType("text/html");
        this.errorMessage.setBorder(BorderFactory.createEmptyBorder());
        this.errorMessage.setEditable(false);
        this.errorMessage.setHighlighter(null);
        this.errorMessage.setText(message);
        setActions(actions, false);

        fill(title, new ImagePanel(() -> Utils.getIconImage("/assets/image/default-image.png").getImage()),
            errorMessage, row);
    }

    public void setActions(@Nullable Action[] actions) {
        setActions(actions, true);
    }

    private void setActions(@Nullable Action[] actions, boolean revalidate) {
        if (actions != null)
            for (Action action : actions) {
                row.add(action.toButton());
            }

        if (revalidate) {
            revalidate();
            repaint();
        }
    }

    public void setMessage(String message) {
        errorMessage.setText(message);
    }

    @Override
    public void onRelocalization() {
        title.setText(GetText.tr("Nothing To Show"));
    }

    /**
     * Its page keeps it while it isn't shown, and only what is shown gets the new colours by itself
     */
    @Override
    public void onThemeChange() {
        SwingUtilities.updateComponentTreeUI(this);
    }

    public static class Action {
        public final String name;
        public final ActionListener onClicked;

        public Action(String name, ActionListener onClicked) {
            this.name = name;
            this.onClicked = onClicked;
        }

        public JButton toButton() {
            JButton button = new JButton(name);
            button.addActionListener(onClicked);
            return button;
        }

        /**
         * Everything that adds an instance or server is on one page, so one button is enough
         */
        public static Action createAddAction() {
            return new NilCard.Action(GetText.tr("Add"), e -> PacksBrowserTab.open()) {
                @Override
                public JButton toButton() {
                    JButton button = super.toButton();
                    button.setName("add");
                    button.setIcon(LineIcon.PLUS.at(12));
                    button.setIconTextGap(8);
                    return button;
                }
            };
        }
    }
}
