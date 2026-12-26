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

import javax.swing.AbstractButton;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.SwingConstants;
import javax.swing.UIManager;

import com.atlauncher.App;
import com.atlauncher.data.Instance;
import com.atlauncher.data.MicrosoftAccount;
import com.atlauncher.data.Server;
import com.atlauncher.evnt.listener.RelocalizationListener;
import com.atlauncher.evnt.listener.ThemeListener;
import com.atlauncher.evnt.manager.RelocalizationManager;
import com.atlauncher.evnt.manager.ThemeManager;
import com.atlauncher.managers.AccountManager;
import com.atlauncher.managers.InstanceManager;
import com.atlauncher.managers.ServerManager;
import com.atlauncher.utils.Utils;

/**
 * The card of an instance or server. Clicking its name shows only the name, which is remembered for each account.
 */
public class CollapsiblePanel extends Card implements ThemeListener, RelocalizationListener {
    public static final long serialVersionUID = -343234;

    private final JButton arrow = createArrowButton();
    private Server server = null;
    private Instance instance = null;
    private boolean collapsed = false;

    /**
     * @param instance            Given instance
     * @param instanceTitleFormat Title format for said instance
     */
    public CollapsiblePanel(Instance instance, String instanceTitleFormat) {
        this.instance = instance;
        String title;

        try {
            title = String.format(instanceTitleFormat, instance.launcher.name, instance.launcher.pack,
                instance.launcher.version, instance.id);
        } catch (Throwable t) {
            title = instance.launcher.name;
        }

        if (instance.launcher.isPlayable) {
            arrow.setText(title);
            arrow.setForeground(UIManager.getColor("CollapsiblePanel.normal"));
        } else {
            arrow.setText(title + " - " + "Corrupted)");
            arrow.setForeground(UIManager.getColor("CollapsiblePanel.error"));
        }
        listen();
    }

    public CollapsiblePanel(Server server) {
        this.server = server;
        arrow.setText(server.name + " (" + server.pack + " " + server.version + ")");
        arrow.setForeground(UIManager.getColor("CollapsiblePanel.normal"));
        listen();
    }

    private void listen() {
        ThemeManager.addListener(this);
        RelocalizationManager.addListener(this);
    }

    /**
     * Puts the parts below and beside the name, and hides them again if the user did so before
     *
     * @param icons see {@link #withIcons}
     */
    protected void fillBody(JComponent picture, JComponent text, JComponent buttons, JButton delete,
        JComponent... icons) {
        fillBody(withIcons(arrow, delete, icons), picture, text, buttons);
    }

    /**
     * The same without icons beside the name
     */
    protected void fillBody(JComponent picture, JComponent text, JComponent buttons) {
        fillBody(arrow, picture, text, buttons);
    }

    private void fillBody(JComponent title, JComponent picture, JComponent text, JComponent buttons) {
        fill(title, picture, text, buttons);

        MicrosoftAccount selectedAccount = AccountManager.getSelectedAccount();
        setCollapsed(selectedAccount != null && (instance != null
            ? selectedAccount.collapsedInstances.contains(instance.launcher.name)
            : selectedAccount.collapsedServers.contains(server.name)));
    }

    /**
     * @param collapse When set to true, the panel is collapsed, else it is expanded
     */
    public void setCollapsed(boolean collapse) {
        collapsed = collapse;
        arrow.setIcon(Utils.getIconImage(App.THEME.getIconPath(collapse ? "collapsed" : "expanded")));
        setFolded(collapse);
        revalidate();
        repaint();
    }

    public boolean isCollapsed() {
        return collapsed;
    }

    /**
     * Returns a button with an arrow icon and a collapse/expand action listener.
     */
    private JButton createArrowButton() {
        JButton button = new JButton();
        button.setBorder(BorderFactory.createEmptyBorder());
        button.setVerticalTextPosition(AbstractButton.CENTER);
        button.setHorizontalTextPosition(AbstractButton.LEFT);
        button.setHorizontalAlignment(SwingConstants.LEADING);
        button.setFont(App.THEME.getBoldFont().deriveFont(16f));
        button.setFocusable(false);
        button.setContentAreaFilled(false);
        button.addActionListener(e -> {
            setCollapsed(!isCollapsed());
            if (AccountManager.getSelectedAccount() != null) {
                if (instance != null) {
                    InstanceManager.setInstanceVisbility(instance, isCollapsed());
                } else if (server != null) {
                    ServerManager.setServerVisibility(server, isCollapsed());
                }
            }
        });
        button.setCursor(new Cursor(Cursor.HAND_CURSOR));
        return button;
    }

    /**
     * Puts everything in its place, which depends on the theme. Calls one of the two fillBody.
     */
    protected void arrange() {
    }

    @Override
    public void onThemeChange() {
        boolean wasCollapsed = collapsed;
        arrange();
        setCollapsed(wasCollapsed);
    }

    @Override
    public void onRelocalization() {
        arrow.setFont(App.THEME.getBoldFont().deriveFont(16f));
    }
}
