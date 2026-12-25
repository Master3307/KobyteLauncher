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
package com.atlauncher.gui;

import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.SystemTray;
import java.awt.event.ComponentAdapter;
import java.awt.event.ComponentEvent;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.util.HashMap;
import java.util.Map;
import java.util.Map.Entry;

import javax.swing.BorderFactory;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JTabbedPane;
import javax.swing.SwingConstants;
import javax.swing.WindowConstants;

import com.atlauncher.App;
import com.atlauncher.constants.Constants;
import com.atlauncher.constants.UIConstants;
import com.atlauncher.evnt.listener.RelocalizationListener;
import com.atlauncher.evnt.manager.RelocalizationManager;
import com.atlauncher.evnt.manager.TabChangeManager;
import com.atlauncher.evnt.manager.ThemeManager;
import com.atlauncher.gui.components.LauncherBottomBar;
import com.atlauncher.gui.tabs.AboutTab;
import com.atlauncher.gui.tabs.InstancesTab;
import com.atlauncher.gui.tabs.PacksBrowserTab;
import com.atlauncher.gui.tabs.ServersTab;
import com.atlauncher.gui.tabs.SettingsTab;
import com.atlauncher.gui.tabs.Tab;
import com.atlauncher.gui.tabs.accounts.AccountsTab;
import com.atlauncher.gui.tabs.skins.SkinsTab;
import com.atlauncher.gui.tabs.tools.ToolsTab;
import com.atlauncher.managers.LogManager;
import com.atlauncher.managers.PerformanceManager;
import com.atlauncher.network.Analytics;
import com.atlauncher.themes.ATLauncherLaf;
import com.atlauncher.themes.Cube;
import com.atlauncher.utils.MicrosoftAuthAPI;
import com.atlauncher.utils.Utils;
import com.formdev.flatlaf.FlatClientProperties;

public final class LauncherFrame extends JFrame implements RelocalizationListener {
    public JTabbedPane tabbedPane;

    private Map<Integer, Tab> tabs = new HashMap<>();

    public LauncherFrame(boolean show) {
        LogManager.info("Launcher opening");
        LogManager.info(Constants.LAUNCHER_NAME + " by MrKoby07* :D");
        LogManager.info("*and a lot of Claude AI");

        App.launcher.setParentFrame(this);
        setTitle(Constants.LAUNCHER_NAME + (MicrosoftAuthAPI.canSignIn() ? "" : " Demo"));
        setDefaultCloseOperation(WindowConstants.EXIT_ON_CLOSE);
        setResizable(true);
        setLayout(new BorderLayout());
        setIconImage(Utils.getImage("/assets/image/icon.png"));

        setMinimumSize(new Dimension(1200, 700));
        setLocationRelativeTo(null);

        try {
            if (App.settings.rememberWindowSizePosition && App.settings.launcherSize != null) {
                setSize(App.settings.launcherSize);
            }

            if (App.settings.rememberWindowSizePosition && App.settings.launcherPosition != null) {
                setLocation(App.settings.launcherPosition);
            }
        } catch (Exception e) {
            LogManager.logStackTrace("Error setting custom remembered window size settings", e);
        }

        LogManager.info("Setting up Bottom Bar");
        LauncherBottomBar bottomBar = new LauncherBottomBar();
        LogManager.info("Finished Setting up Bottom Bar");

        LogManager.info("Setting up Tabs");
        setupTabs(); // Setup the JTabbedPane
        LogManager.info("Finished Setting up Tabs");

        this.add(tabbedPane, BorderLayout.CENTER);
        this.add(bottomBar, BorderLayout.SOUTH);

        if (show) {
            LogManager.info("Showing Launcher");
            setVisible(true);

            addWindowListener(new WindowAdapter() {
                @Override
                public void windowClosing(WindowEvent windowEvent) {
                    try {
                        if (SystemTray.isSupported()) {
                            SystemTray.getSystemTray().remove(App.trayIcon);
                        }
                    } catch (Exception ignored) {
                        // ignored
                    }
                }
            });
        }

        RelocalizationManager.addListener(this);

        addComponentListener(new ComponentAdapter() {

            @Override
            public void componentResized(ComponentEvent evt) {
                Component c = (Component) evt.getSource();

                if (App.settings.rememberWindowSizePosition) {
                    App.settings.launcherSize = c.getSize();
                    App.settings.save();
                }
            }

            @Override
            public void componentMoved(ComponentEvent evt) {
                Component c = (Component) evt.getSource();

                if (App.settings.rememberWindowSizePosition) {
                    App.settings.launcherPosition = c.getLocation();
                    App.settings.save();
                }
            }
        });
    }

    /**
     * Setup the individual tabs used in the Launcher sidebar
     */
    private void setupTabs() {
        tabbedPane = new JTabbedPane(JTabbedPane.RIGHT);
        tabbedPane.setName("mainTabs");
        tabbedPane.putClientProperty(FlatClientProperties.STYLE_CLASS, "navigation");
        JLabel logo = createLogo();
        tabbedPane.putClientProperty(FlatClientProperties.TABBED_PANE_LEADING_COMPONENT, logo);
        // the tabs alone decide the width otherwise, and cut off our name
        tabbedPane.putClientProperty(FlatClientProperties.TABBED_PANE_MINIMUM_TAB_WIDTH,
            logo.getPreferredSize().width);

        PerformanceManager.start("packsBrowserTab");
        PacksBrowserTab packsBrowserTab = new PacksBrowserTab();
        this.tabs.put(UIConstants.LAUNCHER_CREATE_PACK_TAB, packsBrowserTab);
        App.launcher.setPacksBrowserPanel(packsBrowserTab);
        PerformanceManager.end("packsBrowserTab");

        PerformanceManager.start("instancesTab");
        InstancesTab instancesTab = new InstancesTab();
        this.tabs.put(UIConstants.LAUNCHER_INSTANCES_TAB, instancesTab);
        PerformanceManager.end("instancesTab");

        PerformanceManager.start("serversTab");
        ServersTab serversTab = new ServersTab();
        this.tabs.put(UIConstants.LAUNCHER_SERVERS_TAB, serversTab);
        PerformanceManager.end("serversTab");

        PerformanceManager.start("accountsTab");
        AccountsTab accountsTab = new AccountsTab();
        this.tabs.put(UIConstants.LAUNCHER_ACCOUNTS_TAB, accountsTab);
        PerformanceManager.end("accountsTab");

        PerformanceManager.start("skinsTab");
        SkinsTab skinsTab = new SkinsTab();
        this.tabs.put(UIConstants.LAUNCHER_SKINS_TAB, skinsTab);
        PerformanceManager.end("skinsTab");

        PerformanceManager.start("toolsTab");
        ToolsTab toolsTab = new ToolsTab();
        this.tabs.put(UIConstants.LAUNCHER_TOOLS_TAB, toolsTab);
        PerformanceManager.end("toolsTab");

        PerformanceManager.start("settingsTab");
        SettingsTab settingsTab = new SettingsTab();
        this.tabs.put(UIConstants.LAUNCHER_SETTINGS_TAB, settingsTab);
        PerformanceManager.end("settingsTab");

        PerformanceManager.start("aboutTab");
        AboutTab aboutTab = new AboutTab();
        PerformanceManager.end("aboutTab");
        this.tabs.put(UIConstants.LAUNCHER_ABOUT_TAB, aboutTab);

        tabbedPane.setFont(App.THEME.getTabFont());
        for (Tab tab : this.tabs.values()) {
            this.tabbedPane.addTab(tab.getTitle(), (JPanel) tab);
        }
        tabbedPane.setOpaque(true);
        tabbedPane.setSelectedIndex(UIConstants.fromSavedTab(App.settings.selectedTabOnStartup));
        TabChangeManager.post(tabbedPane.getSelectedIndex());

        tabbedPane.addChangeListener(e -> {
            Analytics.sendScreenView(((Tab) tabbedPane.getSelectedComponent()).getAnalyticsScreenViewName());
            TabChangeManager.post(tabbedPane.getSelectedIndex());
        });
    }

    /**
     * Our logo above the tabs, like in the header of the website
     */
    private static JLabel createLogo() {
        JLabel logo = new JLabel("Kobyte", Cube.getIcon(40), SwingConstants.LEADING);
        logo.setFont(App.THEME.getTabFont().deriveFont(ATLauncherLaf.LOGO_SIZE));
        logo.setIconTextGap(8);
        logo.setBorder(BorderFactory.createEmptyBorder(12, 14, 12, 14));
        logo.setOpaque(true);
        logo.putClientProperty(FlatClientProperties.STYLE, "background: $Navigation.background");
        ThemeManager.addListener(() -> logo.setIcon(Cube.getIcon(40)));
        return logo;
    }

    @Override
    public void onRelocalization() {
        for (Entry<Integer, Tab> entry : this.tabs.entrySet()) {
            this.tabbedPane.setTitleAt(entry.getKey(), entry.getValue().getTitle());
        }

        tabbedPane.setFont(App.THEME.getTabFont());
    }
}
