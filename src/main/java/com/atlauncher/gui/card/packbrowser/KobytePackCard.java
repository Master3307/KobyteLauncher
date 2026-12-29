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
package com.atlauncher.gui.card.packbrowser;

import java.awt.Dimension;

import javax.swing.JButton;
import javax.swing.JTextArea;
import javax.swing.SwingConstants;

import org.mini2Dx.gettext.GetText;

import com.atlauncher.constants.Constants;
import com.atlauncher.data.KobytePack;
import com.atlauncher.evnt.listener.RelocalizationListener;
import com.atlauncher.evnt.manager.RelocalizationManager;
import com.atlauncher.gui.PackImporter;
import com.atlauncher.gui.components.BackgroundImageLabel;
import com.atlauncher.gui.components.Card;
import com.atlauncher.gui.components.PrimaryButton;

/**
 * One of our own packs on the Kobyte tab, with its picture, description and install button.
 */
public class KobytePackCard extends Card implements RelocalizationListener {
    private final JButton installButton = new PrimaryButton(GetText.tr("Install"));

    public KobytePackCard(final KobytePack pack) {
        RelocalizationManager.addListener(this);

        BackgroundImageLabel imageLabel = new BackgroundImageLabel(
            pack.icon == null ? null : Constants.getPacksServer() + "/" + pack.icon, PICTURE_HEIGHT, PICTURE_HEIGHT);
        imageLabel.setPreferredSize(new Dimension(PICTURE_HEIGHT, PICTURE_HEIGHT));
        imageLabel.setHorizontalAlignment(SwingConstants.CENTER);

        JTextArea descArea = new JTextArea("Minecraft " + pack.minecraft
            + (pack.description == null || pack.description.isEmpty() ? "" : "\n\n" + pack.description));
        descArea.setLineWrap(true);
        descArea.setEditable(false);
        descArea.setFocusable(false);
        descArea.setHighlighter(null);
        descArea.setWrapStyleWord(true);

        installButton.addActionListener(e -> PackImporter.installKobytePack(this, pack));

        fill(title(pack.name + " " + pack.version), imageLabel, descArea, buttons(installButton));
    }

    @Override
    public void onRelocalization() {
        installButton.setText(GetText.tr("Install"));
    }
}
