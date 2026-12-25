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

import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.FlowLayout;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JPanel;
import javax.swing.JSplitPane;
import javax.swing.JTextArea;
import javax.swing.SwingConstants;
import javax.swing.border.TitledBorder;

import org.mini2Dx.gettext.GetText;

import com.atlauncher.App;
import com.atlauncher.builders.HTMLBuilder;
import com.atlauncher.constants.Constants;
import com.atlauncher.constants.UIConstants;
import com.atlauncher.data.KobytePack;
import com.atlauncher.evnt.listener.RelocalizationListener;
import com.atlauncher.evnt.manager.RelocalizationManager;
import com.atlauncher.gui.components.BackgroundImageLabel;
import com.atlauncher.gui.dialogs.ProgressDialog;
import com.atlauncher.managers.AccountManager;
import com.atlauncher.managers.DialogManager;
import com.atlauncher.utils.ImportPackUtils;

/**
 * One of our own packs on the Kobyte tab, with its picture, description and install button.
 */
public class KobytePackCard extends JPanel implements RelocalizationListener {
    private final KobytePack pack;
    private final JButton installButton = new JButton(GetText.tr("Install"));

    public KobytePackCard(final KobytePack pack) {
        super(new BorderLayout());
        this.pack = pack;
        setBorder(BorderFactory.createTitledBorder(null, pack.name + " " + pack.version, TitledBorder.LEADING,
            TitledBorder.DEFAULT_POSITION, App.THEME.getBoldFont().deriveFont(15f)));

        RelocalizationManager.addListener(this);

        BackgroundImageLabel imageLabel = new BackgroundImageLabel(
            pack.icon == null ? null : Constants.getPacksServer() + "/" + pack.icon, 150, 150);
        imageLabel.setPreferredSize(new Dimension(300, 150));
        imageLabel.setHorizontalAlignment(SwingConstants.CENTER);

        JTextArea descArea = new JTextArea("Minecraft " + pack.minecraft
            + (pack.description == null || pack.description.isEmpty() ? "" : "\n\n" + pack.description));
        descArea.setLineWrap(true);
        descArea.setEditable(false);
        descArea.setFocusable(false);
        descArea.setHighlighter(null);
        descArea.setWrapStyleWord(true);

        installButton.addActionListener(e -> install());
        JPanel buttonsPanel = new JPanel(new FlowLayout(FlowLayout.CENTER, 5, 0));
        buttonsPanel.setBorder(BorderFactory.createEmptyBorder(5, 0, 5, 0));
        buttonsPanel.add(installButton);

        JPanel actionsPanel = new JPanel(new BorderLayout());
        actionsPanel.add(descArea, BorderLayout.CENTER);
        actionsPanel.add(buttonsPanel, BorderLayout.SOUTH);
        actionsPanel.setPreferredSize(new Dimension(actionsPanel.getPreferredSize().width, 155));

        JSplitPane splitter = new JSplitPane(JSplitPane.HORIZONTAL_SPLIT, imageLabel, actionsPanel);
        splitter.setEnabled(false);
        add(splitter, BorderLayout.CENTER);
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
