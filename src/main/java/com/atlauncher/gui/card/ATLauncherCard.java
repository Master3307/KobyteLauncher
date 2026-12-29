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
import com.atlauncher.gui.components.Card;
import com.atlauncher.gui.components.ImagePanel;
import com.atlauncher.gui.components.PrimaryButton;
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
        playButton.addActionListener(e -> play());
        fill(title(pack.name), new ImagePanel(() -> getPicture(pack.folder.resolve("instance.png")).getImage()), text,
            buttons(playButton));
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
