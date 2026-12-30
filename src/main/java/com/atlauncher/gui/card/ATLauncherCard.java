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
package com.atlauncher.gui.card;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import javax.swing.BorderFactory;
import javax.swing.ImageIcon;
import javax.swing.JButton;
import javax.swing.JTextArea;
import javax.swing.Timer;

import org.mini2Dx.gettext.GetText;

import com.atlauncher.App;
import com.atlauncher.data.Instance;
import com.atlauncher.data.MicrosoftAccount;
import com.atlauncher.gui.components.Card;
import com.atlauncher.gui.components.ImagePanel;
import com.atlauncher.gui.components.PrimaryButton;
import com.atlauncher.gui.dialogs.ProgressDialog;
import com.atlauncher.managers.DialogManager;
import com.atlauncher.managers.LogManager;
import com.atlauncher.packs.ATLauncherPacks;
import com.atlauncher.packs.FoundPack;
import com.atlauncher.utils.ThumbnailCache;
import com.atlauncher.utils.Utils;

/**
 * An instance of ATLauncher on our page of instances, see {@link ATLauncherPacks}. It can only be played: everything
 * else would change files that belong to ATLauncher.
 */
public class ATLauncherCard extends Card {
    /**
     * How long the button rests, because it takes a while until ATLauncher shows something
     */
    private static final int REST = 10_000;

    private final FoundPack pack;
    private final JButton playButton = new PrimaryButton(GetText.tr("Play"));

    public ATLauncherCard(FoundPack pack) {
        this.pack = pack;
        JTextArea text = new JTextArea("Minecraft " + pack.minecraft
            + (pack.loader == null ? "" : ", " + pack.getLoaderName()));
        text.setEditable(false);
        text.setFocusable(false);
        text.setHighlighter(null);
        text.setBorder(BorderFactory.createEmptyBorder());
        playButton.addActionListener(e -> {
            if (ATLauncherPacks.areStartedHere()) {
                start();
            } else {
                play();
            }
        });
        fill(title(pack.name), new ImagePanel(() -> getPicture(pack.folder.resolve("instance.png")).getImage()), text,
            buttons(playButton));
    }

    /**
     * Without ATLauncher, except when its sign-in is too old
     */
    private void start() {
        if (App.launcher.minecraftLaunched) {
            return;
        }
        try {
            MicrosoftAccount account = ATLauncherPacks.readAccount(pack);
            if (account == null) {
                int answer = DialogManager.optionDialog().setTitle(GetText.tr("Sign-in Expired"))
                    .setContent(GetText.tr(
                        "ATLauncher's sign-in lasts about a day, and only ATLauncher can renew it. Let it start the game this once."))
                    .addOption(GetText.tr("Start With ATLauncher"), true).addOption(GetText.tr("Cancel"))
                    .setType(DialogManager.INFO).show();
                if (answer == 0) {
                    play();
                }
                return;
            }

            ProgressDialog<Instance> dialog = new ProgressDialog<>(GetText.tr("Preparing For Launch"), 0,
                GetText.tr("Taking over the game's files from ATLauncher"), App.launcher.getParent());
            dialog.addThread(new Thread(() -> {
                try {
                    dialog.setReturnValue(ATLauncherPacks.load(pack));
                } catch (IOException | RuntimeException e) {
                    LogManager.logStackTrace("ATLauncher's instance can't be read", e);
                }
                dialog.close();
            }));
            dialog.start();
            Instance instance = dialog.getReturnValue();
            if (instance == null && !dialog.wasClosed) {
                throw new IOException("There is no instance");
            }
            if (instance != null && instance.launch(account, false)) {
                App.launcher.setMinecraftLaunched(true);
            }
        } catch (IOException e) {
            LogManager.logStackTrace("ATLauncher's instance didn't start", e);
            DialogManager.okDialog().setTitle(GetText.tr("Can't Start {0}", pack.name))
                .setContent(GetText.tr("ATLauncher's files couldn't be read. The console shows the reason."))
                .setType(DialogManager.ERROR).show();
        }
    }

    private void play() {
        try {
            ATLauncherPacks.play(pack);
        } catch (IOException e) {
            LogManager.logStackTrace("ATLauncher didn't start", e);
            DialogManager.okDialog().setTitle(GetText.tr("ATLauncher Didn't Start"))
                .setContent(GetText.tr("ATLauncher couldn't be started. Open it yourself and play from there."))
                .setType(DialogManager.ERROR).show();
            return;
        }
        // #. {0} is the name of an instance
        App.TOASTER.pop(GetText.tr("ATLauncher is starting {0}", pack.name));
        playButton.setEnabled(false);
        Timer timer = new Timer(REST, e -> playButton.setEnabled(true));
        timer.setRepeats(false);
        timer.start();
    }

    private static ImageIcon getPicture(Path file) throws IOException {
        ImageIcon picture = Files.exists(file) ? ThumbnailCache.loadCard(file) : null;
        return picture == null ? Utils.getIconImage("/assets/image/default-image.png") : picture;
    }
}
