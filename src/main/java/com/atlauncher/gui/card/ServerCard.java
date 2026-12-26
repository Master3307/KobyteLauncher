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

import java.awt.Cursor;
import java.awt.FlowLayout;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JMenuItem;
import javax.swing.JPopupMenu;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;
import javax.swing.UIManager;

import org.mini2Dx.gettext.GetText;

import com.atlauncher.App;
import com.atlauncher.data.Server;
import com.atlauncher.gui.AddMods;
import com.atlauncher.gui.SideWindows;
import com.atlauncher.gui.components.CollapsiblePanel;
import com.atlauncher.gui.components.DropDownButton;
import com.atlauncher.gui.components.ImagePanel;
import com.atlauncher.gui.components.LineIcon;
import com.atlauncher.gui.components.PrimaryButton;
import com.atlauncher.gui.dialogs.EditModsDialog;
import com.atlauncher.gui.dialogs.PackCheckDialog;
import com.atlauncher.gui.dialogs.ProgressDialog;
import com.atlauncher.managers.DialogManager;
import com.atlauncher.managers.ServerManager;
import com.atlauncher.network.Analytics;
import com.atlauncher.network.analytics.AnalyticsEvent;
import com.atlauncher.utils.OS;
import com.formdev.flatlaf.FlatClientProperties;

public class ServerCard extends CollapsiblePanel {

    private final Server server;
    private final ImagePanel image;
    private final JPopupMenu launchPopupMenu = new JPopupMenu();
    private final JMenuItem launchAndCloseMenuItem = new JMenuItem(GetText.tr("Launch & Close"));
    private final DropDownButton launchButton = new DropDownButton(GetText.tr("Launch"), launchPopupMenu, true,
        new MouseAdapter() {
            @Override
            public void mousePressed(MouseEvent e) {
                server.launch("nogui", false);
            }
        });
    private final JPopupMenu launchWithGuiPopupMenu = new JPopupMenu();
    private final JMenuItem launchWithGuiAndCloseMenuItem = new JMenuItem(GetText.tr("Launch With GUI & Close"));
    private final DropDownButton launchWithGui = new DropDownButton(GetText.tr("Launch With GUI"),
        launchWithGuiPopupMenu, true, new MouseAdapter() {
            @Override
            public void mousePressed(MouseEvent e) {
                server.launch(false);
            }
        });
    private final JButton addButton = new JButton(GetText.tr("Add Mods"));
    private final JButton editButton = new JButton(GetText.tr("Edit Mods"));
    private final JButton backupButton = new JButton(GetText.tr("Backup"));
    private final JButton checkButton = new JButton();
    private final JButton deleteButton = new JButton(GetText.tr("Delete"));
    private final JButton openButton = new JButton(GetText.tr("Open Folder"));
    private final JTextArea descArea = new JTextArea();

    private final JPopupMenu getHelpPopupMenu = new JPopupMenu();
    private final JMenuItem discordLinkMenuItem = new JMenuItem(GetText.tr("Discord"));
    private final JMenuItem supportLinkMenuItem = new JMenuItem(GetText.tr("Support"));
    private final JMenuItem websiteLinkMenuItem = new JMenuItem(GetText.tr("Website"));
    private final JMenuItem wikiLinkMenuItem = new JMenuItem(GetText.tr("Wiki"));
    private final JMenuItem sourceLinkMenuItem = new JMenuItem(GetText.tr("Source"));
    private final DropDownButton getHelpButton = new DropDownButton(GetText.tr("Get Help"), getHelpPopupMenu);

    public ServerCard(Server server) {
        super(server);
        this.server = server;
        this.image = new ImagePanel(() -> server.getImage().getImage());
        descArea.setText(server.getPackDescription());
        descArea.setBorder(BorderFactory.createEmptyBorder());
        descArea.setEditable(false);
        descArea.setFocusable(false);
        descArea.setHighlighter(null);
        descArea.setLineWrap(true);
        descArea.setWrapStyleWord(true);
        descArea.setEditable(false);

        descArea.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
                if (e.getClickCount() == 2) {
                    server.startChangeDescription();
                    descArea.setText(server.getPackDescription());
                }
            }
        });

        launchPopupMenu.add(launchAndCloseMenuItem);
        launchWithGuiPopupMenu.add(launchWithGuiAndCloseMenuItem);

        if (server.loaderVersion != null) {
            // Paper/Purpur only supports plugins and not mods, so update the button text to be clear
            if (server.loaderVersion.isPaper() || server.loaderVersion.isPurpur()) {
                this.addButton.setText(GetText.tr("Add Plugins"));
                this.editButton.setText(GetText.tr("Edit Plugins"));
            }
        } else {
            this.editButton.setVisible(false);
        }

        this.getHelpButton.setVisible(server.showGetHelpButton());

        // unfortunately OSX doesn't allow us to pass arguments with open and Terminal
        if (OS.isMac()) {
            this.launchButton.setVisible(false);
        }
        (OS.isMac() ? this.launchWithGui : this.launchButton)
            .putClientProperty(FlatClientProperties.STYLE_CLASS, PrimaryButton.STYLE_CLASS);

        arrange();

        setupButtonPopupMenus();

        this.addActionListeners();
        this.addMouseListeners();
    }

    @Override
    protected void arrange() {
        setIcons();
        JScrollPane text = new JScrollPane(descArea, JScrollPane.VERTICAL_SCROLLBAR_AS_NEEDED,
            JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
        if (UIManager.getBoolean("Launcher.originalLayout")) {
            fillBody(this.image, text, buttons(FlowLayout.CENTER, this.launchButton, this.launchWithGui, lineBreak(),
                this.addButton, this.editButton, this.backupButton, this.deleteButton, this.getHelpButton,
                this.checkButton, this.openButton));
            return;
        }
        fillBody(this.image, text, buttons(this.launchButton, this.launchWithGui, this.editButton, this.addButton,
            this.backupButton), this.deleteButton, this.getHelpButton, this.checkButton, this.openButton);
    }

    private void addActionListeners() {
        this.launchAndCloseMenuItem.addActionListener(e -> server.launch("nogui", true));
        this.launchWithGuiAndCloseMenuItem.addActionListener(e -> server.launch(true));
        this.addButton.addActionListener(e -> {
            Analytics.trackEvent(AnalyticsEvent.forServerEvent("server_add_mods", server));
            AddMods.open(addButton, server, () -> {
            });
        });
        this.editButton.addActionListener(e -> {
            Analytics.trackEvent(AnalyticsEvent.forServerEvent("server_edit_mods", server));
            SideWindows.open("mods", server, () -> new EditModsDialog(server), () -> {
            });
        });
        this.backupButton.addActionListener(e -> server.backup());
        this.checkButton.addActionListener(e -> PackCheckDialog.show(App.launcher.getParent(), server));
        this.deleteButton.addActionListener(e -> {
            int ret = DialogManager.yesNoDialog(false).setTitle(GetText.tr("Delete Server"))
                .setContent(GetText.tr("Are you sure you want to delete this server?")).setType(DialogManager.ERROR)
                .show();

            if (ret == DialogManager.YES_OPTION) {
                Analytics.trackEvent(AnalyticsEvent.forServerEvent("server_delete", server));
                final ProgressDialog<Object> dialog = new ProgressDialog<>(GetText.tr("Deleting Server"), 0,
                    GetText.tr("Deleting Server. Please wait..."), null, App.launcher.getParent());
                dialog.addThread(new Thread(() -> {
                    ServerManager.removeServer(server);
                    dialog.close();
                    App.TOASTER.pop(GetText.tr("Deleted Server Successfully"));
                }));
                dialog.start();
            }
        });
        this.openButton.addActionListener(e -> OS.openFileExplorer(server.getRoot()));
    }

    private void addMouseListeners() {
        this.image.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
                if (e.getButton() == MouseEvent.BUTTON1 && e.getClickCount() >= 2) {
                    if (OS.isMac()) {
                        server.launch(false);
                    } else {
                        server.launch("nogui", false);
                    }
                } else if (e.getButton() == MouseEvent.BUTTON3) {
                    JPopupMenu rightClickMenu = new JPopupMenu();

                    JMenuItem changeDescriptionItem = new JMenuItem(GetText.tr("Change Description"));
                    rightClickMenu.add(changeDescriptionItem);

                    JMenuItem changeImageItem = new JMenuItem(GetText.tr("Change Image"));
                    rightClickMenu.add(changeImageItem);

                    rightClickMenu.show(image, e.getX(), e.getY());

                    changeDescriptionItem.addActionListener(e14 -> {
                        server.startChangeDescription();
                        descArea.setText(server.getPackDescription());
                    });

                    changeImageItem.addActionListener(e13 -> {
                        server.startChangeImage();
                        image.setImage(server.getImage().getImage());
                    });
                }
            }

            @Override
            public void mouseEntered(MouseEvent e) {
                super.mouseEntered(e);
                setCursor(new Cursor(Cursor.HAND_CURSOR));
            }

            @Override
            public void mouseExited(MouseEvent e) {
                super.mouseExited(e);
                setCursor(new Cursor(Cursor.DEFAULT_CURSOR));
            }
        });
    }

    private void setupButtonPopupMenus() {
        if (server.showGetHelpButton()) {
            if (server.getDiscordInviteUrl() != null) {
                discordLinkMenuItem.addActionListener(e -> OS.openWebBrowser(server.getDiscordInviteUrl()));
                getHelpPopupMenu.add(discordLinkMenuItem);
            }

            if (server.getSupportUrl() != null) {
                supportLinkMenuItem.addActionListener(e -> OS.openWebBrowser(server.getSupportUrl()));
                getHelpPopupMenu.add(supportLinkMenuItem);
            }

            if (server.getWebsiteUrl() != null) {
                websiteLinkMenuItem.addActionListener(e -> OS.openWebBrowser(server.getWebsiteUrl()));
                getHelpPopupMenu.add(websiteLinkMenuItem);
            }

            if (server.getWikiUrl() != null) {
                wikiLinkMenuItem.addActionListener(e -> OS.openWebBrowser(server.getWikiUrl()));
                getHelpPopupMenu.add(wikiLinkMenuItem);
            }

            if (server.getSourceUrl() != null) {
                sourceLinkMenuItem.addActionListener(e -> OS.openWebBrowser(server.getSourceUrl()));
                getHelpPopupMenu.add(sourceLinkMenuItem);
            }
        }
    }

    private void setIcons() {
        LineIcon.PULSE.putOn(this.checkButton, GetText.tr("Check Pack"));
        LineIcon.DELETE.putOn(this.deleteButton, GetText.tr("Delete"));
        LineIcon.HELP.putOn(this.getHelpButton, GetText.tr("Get Help"));
        LineIcon.FOLDER.putOn(this.openButton, GetText.tr("Open Folder"));
    }

    @Override
    public void onRelocalization() {
        setIcons();
        this.launchButton.setText(GetText.tr("Launch"));
        this.launchAndCloseMenuItem.setText(GetText.tr("Launch & Close"));
        this.launchWithGui.setText(GetText.tr("Launch With GUI"));
        this.launchWithGuiAndCloseMenuItem.setText(GetText.tr("Launch With GUI & Close"));
        this.backupButton.setText(GetText.tr("Backup"));

        // Paper/Purpur only supports plugins and not mods, so update the button text to be clear
        if (server.loaderVersion != null && (server.loaderVersion.isPaper() || server.loaderVersion.isPurpur())) {
            this.addButton.setText(GetText.tr("Add Plugins"));
            this.editButton.setText(GetText.tr("Edit Plugins"));
        } else {
            this.addButton.setText(GetText.tr("Add Mods"));
            this.editButton.setText(GetText.tr("Edit Mods"));
        }
    }
}
