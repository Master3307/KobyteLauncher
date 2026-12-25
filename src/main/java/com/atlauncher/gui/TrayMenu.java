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

import java.awt.Frame;
import java.awt.SystemTray;
import java.awt.Window;
import java.util.Comparator;

import javax.swing.JMenu;
import javax.swing.JMenuItem;
import javax.swing.JPopupMenu;
import javax.swing.SwingUtilities;

import org.mini2Dx.gettext.GetText;

import com.atlauncher.App;
import com.atlauncher.FileSystem;
import com.atlauncher.builders.HTMLBuilder;
import com.atlauncher.constants.UIConstants;
import com.atlauncher.data.ConsoleState;
import com.atlauncher.data.Instance;
import com.atlauncher.evnt.manager.ConsoleStateManager;
import com.atlauncher.managers.DialogManager;
import com.atlauncher.managers.InstanceManager;
import com.atlauncher.network.Analytics;
import com.atlauncher.network.analytics.AnalyticsEvent;
import com.atlauncher.utils.OS;

public final class TrayMenu extends JPopupMenu {

    private static final int RECENT_INSTANCES = 5;

    private final JMenuItem showLauncherButton = new JMenuItem(GetText.tr("Show Launcher"));
    private final JMenu startInstanceMenu = new JMenu(GetText.tr("Start Instance"));
    private final JMenuItem settingsButton = new JMenuItem(GetText.tr("Settings"));
    private final JMenuItem killMinecraftButton = new JMenuItem(GetText.tr("Kill Minecraft"));
    private final JMenuItem toggleConsoleButton = new JMenuItem(GetText.tr("Toggle Console"));
    private final JMenuItem killOpenDialogsButton = new JMenuItem(GetText.tr("Kill Open Dialogs"));
    private final JMenuItem openLauncherFolderButton = new JMenuItem(GetText.tr("Open Launcher Folder"));
    private final JMenuItem quitButton = new JMenuItem(GetText.tr("Quit"));

    public TrayMenu() {
        super();

        this.setMinecraftLaunched(false);

        this.add(this.showLauncherButton);
        this.add(this.startInstanceMenu);
        this.addSeparator();
        this.add(this.killMinecraftButton);
        this.add(this.toggleConsoleButton);
        this.addSeparator();
        this.add(this.killOpenDialogsButton);
        this.add(this.openLauncherFolderButton);
        this.add(this.settingsButton);
        this.addSeparator();
        this.add(this.quitButton);

        ConsoleStateManager.getObservable().subscribe(newState-> {
                if (newState == ConsoleState.OPEN) {
                    onConsoleOpen();
                } else {
                    onConsoleClose();
                }
            }
        );

        this.addActionListeners();
    }

    /**
     * Called right before the menu is shown.
     */
    public void refresh() {
        Window launcher = App.launcher == null ? null : App.launcher.getParent();
        this.showLauncherButton.setText(launcher != null && launcher.isVisible() ? GetText.tr("Hide Launcher")
                : GetText.tr("Show Launcher"));
        this.showLauncherButton.setEnabled(launcher != null);
        this.settingsButton.setEnabled(launcher != null);
        this.setMinecraftLaunched(App.launcher != null && App.launcher.minecraftLaunched);

        this.startInstanceMenu.removeAll();
        if (launcher != null && !App.launcher.minecraftLaunched) {
            InstanceManager.getInstances().stream().filter(i -> i.launcher.isPlayable)
                    .sorted(Comparator.comparing(Instance::getLastPlayedOrEpoch).reversed()).limit(RECENT_INSTANCES)
                    .forEach(instance -> this.startInstanceMenu.add(new JMenuItem(instance.launcher.name))
                            .addActionListener(e -> {
                                if (!App.launcher.minecraftLaunched && instance.launch()) {
                                    App.launcher.setMinecraftLaunched(true);
                                }
                            }));
        }
        this.startInstanceMenu.setEnabled(this.startInstanceMenu.getItemCount() != 0);
    }

    public void toggleLauncher() {
        Window launcher = App.launcher == null ? null : App.launcher.getParent();

        if (launcher == null) {
            return;
        }

        if (launcher.isVisible() && ((Frame) launcher).getState() != Frame.ICONIFIED) {
            launcher.setVisible(false);
        } else {
            showLauncher(launcher);
        }
    }

    private static void showLauncher(Window launcher) {
        launcher.setVisible(true);
        ((Frame) launcher).setState(Frame.NORMAL);
        launcher.toFront();
    }

    private void addActionListeners() {
        this.showLauncherButton.addActionListener(e -> toggleLauncher());
        this.settingsButton.addActionListener(e -> {
            App.navigate(UIConstants.LAUNCHER_SETTINGS_TAB);
            showLauncher(App.launcher.getParent());
        });
        this.killMinecraftButton.addActionListener(e -> SwingUtilities.invokeLater(() -> {
            if (App.launcher.minecraftLaunched) {
                int ret = DialogManager.yesNoDialog().setTitle(GetText.tr("Kill Minecraft"))
                        .setContent(new HTMLBuilder().center().text(GetText.tr(
                                "Are you sure you want to kill the Minecraft process?<br/>Doing so can cause corruption of your saves"))
                                .build())
                        .setType(DialogManager.ERROR).show();

                if (ret == DialogManager.YES_OPTION) {
                    Analytics.trackEvent(AnalyticsEvent.simpleEvent("tray_kill_minecraft"));
                    App.launcher.killMinecraft();
                }
            }
        }));
        this.toggleConsoleButton.addActionListener(e -> {
            Analytics.trackEvent(AnalyticsEvent.simpleEvent("tray_toggle_console"));
            App.console.setVisible(!App.console.isVisible());
        });
        this.killOpenDialogsButton.addActionListener(e -> {
            Analytics.trackEvent(AnalyticsEvent.simpleEvent("tray_kill_open_dialogs"));
            for (Frame frame : Frame.getFrames()) {
                for (Window window : frame.getOwnedWindows()) {
                    if (window.getName().startsWith("dialog")) {
                        window.setVisible(false);
                        window.dispose();
                    }
                }
            }
        });
        this.openLauncherFolderButton.addActionListener(e -> {
            Analytics.trackEvent(AnalyticsEvent.simpleEvent("tray_open_launcher_folder"));
            OS.openFileExplorer(FileSystem.BASE_DIR);
        });
        this.quitButton.addActionListener(e -> {
            Analytics.trackEvent(AnalyticsEvent.simpleEvent("tray_quit"));
            try {
                if (SystemTray.isSupported()) {
                    SystemTray.getSystemTray().remove(App.trayIcon);
                }
            } catch (Exception ignored) {
                // ignored
            }

            Analytics.endSession();
            System.exit(0);
        });
    }

    public void setMinecraftLaunched(boolean launched) {
        this.killMinecraftButton.setVisible(launched);
    }

    private void onConsoleClose() {
        this.toggleConsoleButton.setText(GetText.tr("Show Console"));
    }

    private void onConsoleOpen() {
        this.toggleConsoleButton.setText(GetText.tr("Hide Console"));
    }
}
