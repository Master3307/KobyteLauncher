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
package com.atlauncher.gui;

import java.util.ArrayList;
import java.util.List;

import org.mini2Dx.gettext.GetText;

import com.atlauncher.data.Language;
import com.atlauncher.managers.SyncManager;
import com.atlauncher.sync.BackgroundSync;
import com.atlauncher.sync.SyncApi;
import com.atlauncher.sync.SyncItem;
import com.atlauncher.sync.SyncProgress;
import com.atlauncher.utils.FileProgress;

/**
 * What the user reads about a sync, on its page, in the bar at the bottom and in notifications.
 */
public final class SyncTexts {
    private SyncTexts() {
    }

    /**
     * What is copied at the moment, like "Uploading 34 of 83: New World, 97.2 MB of 236.8 MB, about 2 minutes left".
     */
    public static String describe(SyncProgress progress) {
        if (progress.isCancelled()) {
            return GetText.tr("Stopping...");
        }
        if (progress.getStep() == SyncProgress.Step.LOOKING || progress.getKey() == null) {
            return GetText.tr("Looking for changes...");
        }

        List<String> names = SyncItem.decode(progress.getKey());
        String name = names.size() == 1 ? getKindName(names.get(0)) : names.get(names.size() - 1);
        switch (progress.getStep()) {
            case UPLOADING:
                // #. {0} and {1} are numbers, {2} is a name, like "Uploading 34 of 83: New World"
                return GetText.tr("Uploading {0} of {1}: {2}", progress.getNumber(), progress.getCount(), name)
                    + describeSize(progress);
            case DOWNLOADING:
                // #. {0} and {1} are numbers, {2} is a name, like "Downloading 34 of 83: New World"
                return GetText.tr("Downloading {0} of {1}: {2}", progress.getNumber(), progress.getCount(), name)
                    + describeSize(progress);
            default:
                // #. {0} and {1} are numbers, {2} is a name, like "Preparing 34 of 83: New World"
                return GetText.tr("Preparing {0} of {1}: {2}", progress.getNumber(), progress.getCount(), name)
                    + describeSize(progress);
        }
    }

    /**
     * The same with only the numbers, for where there is little room.
     */
    public static String describeShort(SyncProgress progress) {
        return progress.isCancelled() || progress.getKey() == null ? describe(progress)
            // #. {0} and {1} are numbers, like "Syncing 34 of 83"
            : GetText.tr("Syncing {0} of {1}", progress.getNumber(), progress.getCount());
    }

    /**
     * How much is copied and how long the rest takes, with a comma in front. Empty if it is too little to matter.
     */
    private static String describeSize(SyncProgress progress) {
        if (progress.getTotal() == 0) {
            return "";
        }
        // #. {0} and {1} are sizes, like "97.2 MB of 236.8 MB"
        String size = ", " + GetText.tr("{0} of {1}", FileProgress.formatSize(progress.getDone()), FileProgress.formatSize(progress.getTotal()));
        long seconds = progress.getSecondsLeft();
        if (seconds < 0) {
            return size;
        }
        long minutes = (seconds + 59) / 60;
        return size + ", " + (seconds < 60 ? GetText.tr("less than a minute left")
            : GetText.trn("about {0} minute left", "about {0} minutes left", Language.getPlural(minutes), minutes));
    }

    /**
     * How a sync ended, one thing in each line.
     */
    public static List<String> describe(BackgroundSync.Result result) {
        List<String> lines = new ArrayList<>();
        if (result.problem != null) {
            lines.add(getMessage(result.problem));
            return lines;
        }

        if (result.stopped) {
            lines.add(GetText.tr("Stopped. The next sync goes on from here."));
        }
        lines.add(result.run.uploaded + result.run.downloaded == 0 && !result.stopped
            ? GetText.tr("Everything is the same on the server and here.")
            : GetText.tr("Uploaded: {0}, downloaded: {1}", result.run.uploaded, result.run.downloaded));
        if (!result.run.conflicts.isEmpty()) {
            lines.add(GetText.tr("Changed on two computers, so both are kept:") + " " + describe(result.run.conflicts));
        }
        if (!result.run.failed.isEmpty()) {
            lines.add(GetText.tr("Not synced, the console says why:") + " " + describe(result.run.failed));
        }
        if (result.run.downloaded != 0 && SyncManager.getState().kinds.contains("settings")) {
            lines.add(GetText.tr("Some settings only change after a restart."));
        }
        return lines;
    }

    /**
     * The names of the first five items.
     */
    private static String describe(List<String> keys) {
        List<String> names = new ArrayList<>();
        for (String key : keys.subList(0, Math.min(5, keys.size()))) {
            names.add(String.join(" / ", SyncItem.decode(key)));
        }
        return String.join(", ", names) + (keys.size() > 5 ? ", ..." : "");
    }

    /**
     * Our server's own words, or that it can't be reached.
     */
    public static String getMessage(Exception e) {
        return e instanceof SyncApi.SyncException ? e.getMessage()
            : GetText.tr("The sync server can't be reached at the moment. Please try again later.");
    }

    /**
     * The name of a kind of file, as the user reads it.
     */
    public static String getKindName(String kind) {
        switch (kind) {
            case "settings":
                return GetText.tr("Settings");
            case "packs":
                return GetText.tr("Pack lists");
            case "skins":
                return GetText.tr("Skins");
            case "worlds":
                return GetText.tr("Worlds");
            case "configs":
                return GetText.tr("Configs");
            case "screenshots":
                return GetText.tr("Screenshots");
            default:
                return kind;
        }
    }
}
