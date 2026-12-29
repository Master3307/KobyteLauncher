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

import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.Optional;
import java.util.function.Function;

import javax.swing.JProgressBar;
import javax.swing.Timer;

import com.atlauncher.gui.SyncTexts;
import com.atlauncher.sync.BackgroundSync;
import com.atlauncher.sync.SyncProgress;
import com.gitlab.doomsdayrs.lib.rxswing.schedulers.SwingSchedulers;

import io.reactivex.rxjava3.disposables.Disposable;

/**
 * Follows the sync that runs in the background. Not there while none runs.
 */
public final class SyncProgressBar extends JProgressBar {
    /**
     * A look every 200 ms, so that many small files don't flood Swing
     */
    private static final int INTERVAL = 200;
    /**
     * After so many looks at the same item, the bar shows that something still happens
     */
    private static final int STANDS_STILL = 5;

    private final Function<SyncProgress, String> text;
    private final Timer timer = new Timer(INTERVAL, e -> follow());
    private Disposable syncs = Disposable.disposed();
    /**
     * The item that was prepared at the last look, and since how many looks
     */
    private int preparing;
    private int looks;

    /**
     * @param text what is written on it, see {@link SyncTexts}
     */
    private SyncProgressBar(Function<SyncProgress, String> text) {
        super(0, 1000);
        this.text = text;
        setStringPainted(true);
        setVisible(false);
    }

    /**
     * Only looks while there is something to see: a sync runs, and this bar is in a window.
     */
    @Override
    public void addNotify() {
        super.addNotify();
        syncs.dispose();
        syncs = BackgroundSync.getRunning().observeOn(SwingSchedulers.edt()).subscribe(running -> {
            if (running.isPresent()) {
                timer.start();
            } else {
                timer.stop();
            }
            follow();
        });
    }

    @Override
    public void removeNotify() {
        syncs.dispose();
        timer.stop();
        super.removeNotify();
    }

    /**
     * As wide as its page, with everything that is known.
     */
    public static SyncProgressBar createLarge() {
        SyncProgressBar bar = new SyncProgressBar(SyncTexts::describe);
        bar.setMaximumSize(new Dimension(Integer.MAX_VALUE, 24));
        bar.setAlignmentX(LEFT_ALIGNMENT);
        return bar;
    }

    /**
     * For the bar at the bottom of the launcher. A click opens the page about sync.
     */
    public static SyncProgressBar createSmall() {
        SyncProgressBar bar = new SyncProgressBar(SyncTexts::describeShort);
        bar.setName("syncProgress");
        bar.setPreferredSize(new Dimension(190, 24));
        bar.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        bar.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
                SyncProfileButton.openPage();
            }
        });
        return bar;
    }

    private void follow() {
        Optional<SyncProgress> running = BackgroundSync.getRunning().blockingFirst();
        setVisible(running.isPresent());
        if (!running.isPresent()) {
            return;
        }

        SyncProgress progress = running.get();
        // packing a large world copies nothing for a while, and a bar that stands still looks stuck
        boolean isSame = progress.getStep() == SyncProgress.Step.PREPARING && preparing == progress.getNumber();
        preparing = progress.getNumber();
        looks = isSame ? looks + 1 : 0;
        setIndeterminate(progress.isCancelled() || progress.getTotal() == 0 || looks > STANDS_STILL);
        setValue(progress.getTotal() == 0 ? 0 : (int) (1000 * progress.getDone() / progress.getTotal()));
        setString(text.apply(progress));
        setToolTipText(SyncTexts.describe(progress));
    }
}
