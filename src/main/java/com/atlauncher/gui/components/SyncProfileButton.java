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

import java.awt.Color;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.util.Locale;
import java.util.Optional;

import javax.swing.ImageIcon;
import javax.swing.JButton;
import javax.swing.UIManager;

import org.mini2Dx.gettext.GetText;

import com.atlauncher.App;
import com.atlauncher.constants.UIConstants;
import com.atlauncher.evnt.listener.RelocalizationListener;
import com.atlauncher.evnt.manager.RelocalizationManager;
import com.atlauncher.gui.tabs.SettingsTab;
import com.atlauncher.managers.LogManager;
import com.atlauncher.managers.SyncManager;

import com.gitlab.doomsdayrs.lib.rxswing.schedulers.SwingSchedulers;

/**
 * The name and picture of the account that syncs, opens its settings. Not there while sync is off.
 */
public final class SyncProfileButton extends JButton implements RelocalizationListener {
    public SyncProfileButton() {
        setName("syncProfile");
        setVisible(false);
        onRelocalization();
        RelocalizationManager.addListener(this);
        addActionListener(e -> openPage());
        SyncManager.getProfile().observeOn(SwingSchedulers.edt()).subscribe(this::show);

        if (SyncManager.isConnected()) {
            new Thread(() -> {
                try {
                    SyncManager.loadAccount();
                } catch (Exception e) {
                    // the sync page says more when it is opened
                    LogManager.warn("The sync account could not be loaded: " + e.getMessage());
                }
            }, "sync-profile").start();
        }
    }

    /**
     * Opens the page about sync in the settings.
     */
    static void openPage() {
        ((SettingsTab) App.launcherFrame.tabbedPane.getComponentAt(UIConstants.LAUNCHER_SETTINGS_TAB)).showSync();
        App.navigate(UIConstants.LAUNCHER_SETTINGS_TAB);
    }

    /**
     * Shows the account, or hides the button if nobody is signed in.
     */
    private void show(Optional<SyncManager.Profile> profile) {
        setVisible(profile.isPresent());
        profile.ifPresent(p -> {
            setText(p.name);
            setIcon(createIcon(p, 24));
        });
    }

    /**
     * Their picture, or the first letter of their name.
     */
    public static ImageIcon createIcon(SyncManager.Profile profile, int size) {
        BufferedImage image = new BufferedImage(size, size, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = image.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        if (profile.picture != null) {
            g.drawImage(profile.picture, 0, 0, size, size, null);
        } else {
            Color accent = UIManager.getColor("Component.accentColor");
            g.setColor(accent == null ? Color.ORANGE : accent);
            g.fillRect(0, 0, size, size);
            g.setColor(Color.BLACK);
            g.setFont(App.THEME.getBoldFont().deriveFont(Font.BOLD, size * 0.55f));
            String letter = profile.name.substring(0, 1).toUpperCase(Locale.ROOT);
            FontMetrics metrics = g.getFontMetrics();
            g.drawString(letter, (size - metrics.stringWidth(letter)) / 2,
                (size - metrics.getHeight()) / 2 + metrics.getAscent());
        }
        g.dispose();
        return new ImageIcon(image);
    }

    @Override
    public void onRelocalization() {
        setToolTipText(GetText.tr("Your account for sync"));
    }
}
