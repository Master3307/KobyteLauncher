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

import com.atlauncher.App;
import com.atlauncher.builders.HTMLBuilder;
import com.atlauncher.constants.Constants;
import com.atlauncher.constants.UIConstants;
import com.atlauncher.data.KobytePack;
import com.atlauncher.evnt.listener.RelocalizationListener;
import com.atlauncher.evnt.manager.RelocalizationManager;
import com.atlauncher.gui.components.BackgroundImageLabel;
import com.atlauncher.gui.components.Card;
import com.atlauncher.gui.components.PrimaryButton;
import com.atlauncher.gui.dialogs.ProgressDialog;
import com.atlauncher.managers.AccountManager;
import com.atlauncher.managers.DialogManager;
import com.atlauncher.utils.ImportPackUtils;

/**
 * One of our own packs on the Kobyte tab, with its picture, description and install button.
 */
public class KobytePackCard extends Card implements RelocalizationListener {
    private final KobytePack pack;
    private final JButton installButton = new PrimaryButton(GetText.tr("Install"));

    public KobytePackCard(final KobytePack pack) {
        this.pack = pack;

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

        installButton.addActionListener(e -> install());

        fill(title(pack.name + " " + pack.version), imageLabel, descArea, buttons(installButton));
    }

    // shortcut: installs like an imported file, so there is no update button; add one when our packs get new versions
    private void install() {
        if (AccountManager.getSelectedAccount() == null) {
            DialogManager.okDialog().setTitle(GetText.tr("No Account Selected"))
                .setContent(GetText.tr("Cannot create instance as you have no account selected."))
                .setType(DialogManager.ERROR).show();

            if (AccountManager.getAccounts().isEmpty()) {
                App.navigate(UIConstants.LAUNCHER_ACCOUNTS_TAB);
            }
            return;
        }

        final ProgressDialog<Boolean> dialog = new ProgressDialog<>(GetText.tr("Downloading {0}", pack.name), 0,
            GetText.tr("Downloading {0}", pack.name));
        dialog.addThread(new Thread(() -> {
            dialog.setReturnValue(ImportPackUtils.loadFromUrl(Constants.getPacksServer() + "/" + pack.file));
            dialog.close();
        }));
        dialog.start();

        if (!Boolean.TRUE.equals(dialog.getReturnValue())) {
            DialogManager.okDialog().setTitle(GetText.tr("Failed To Import Instance"))
                .setContent(new HTMLBuilder().center().text(GetText.tr(
                    "An error occured when trying to import an instance.<br/><br/>Check the console for more information."))
                    .build())
                .setType(DialogManager.ERROR).show();
        }
    }

    @Override
    public void onRelocalization() {
        installButton.setText(GetText.tr("Install"));
    }
}
