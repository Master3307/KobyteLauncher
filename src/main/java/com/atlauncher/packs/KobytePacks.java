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
package com.atlauncher.packs;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.TimeUnit;

import com.atlauncher.constants.Constants;
import com.atlauncher.data.Instance;
import com.atlauncher.data.KobytePack;
import com.atlauncher.managers.ConfigManager;
import com.atlauncher.managers.LogManager;
import com.atlauncher.network.DownloadException;
import com.atlauncher.network.NetworkClient;
import com.google.gson.reflect.TypeToken;

import io.reactivex.rxjava3.core.Observable;
import io.reactivex.rxjava3.subjects.BehaviorSubject;
import okhttp3.CacheControl;

/**
 * The packs on our own server, and which instances have an older version of one. The list only has the newest version of
 * each, and is always loaded whole, so the server doesn't learn which packs someone has.
 */
public final class KobytePacks {
    private static final BehaviorSubject<List<KobytePack>> ONLINE = BehaviorSubject
        .createDefault(Collections.emptyList());

    private KobytePacks() {
    }

    /**
     * @return all packs, in the order of the server
     * @throws DownloadException with the status 404 if no pack was ever published
     */
    public static List<KobytePack> load() throws DownloadException {
        List<KobytePack> packs = NetworkClient.getCachedWithThrow(Constants.getPacksServer() + "/packs.json",
            new TypeToken<List<KobytePack>>() {}.getType(),
            new CacheControl.Builder().maxAge(10, TimeUnit.MINUTES).build());
        packs = packs == null ? new ArrayList<>() : packs;
        ONLINE.onNext(packs);
        return packs;
    }

    /**
     * Looks for new versions. The cards of the instances follow by themselves.
     */
    public static void checkForUpdates() {
        if (!ConfigManager.getConfigItem("platforms.kobyte.modpacksEnabled", true)) {
            return;
        }
        try {
            load();
        } catch (DownloadException e) {
            LogManager.info("Could not check for updates of Kobyte packs: " + e.getMessage());
        }
    }

    /**
     * Whether there is another version than the installed one. It doesn't matter which is higher: if a new version is
     * taken back, players should get the one before it.
     */
    public static Observable<Boolean> hasUpdate(Instance instance) {
        return ONLINE.map(packs -> find(packs, instance.launcher.kobytePackId)
            .filter(pack -> isOther(pack, instance.launcher.version)).isPresent());
    }

    /**
     * @return the pack of an instance as it is on the server, or null if it isn't there any more
     */
    public static KobytePack get(Instance instance) {
        return find(ONLINE.getValue(), instance.launcher.kobytePackId).orElse(null);
    }

    static Optional<KobytePack> find(List<KobytePack> packs, String id) {
        return packs.stream().filter(pack -> pack.id != null && pack.id.equals(id)).findFirst();
    }

    /**
     * The server removes spaces around a version, the pack itself can have them.
     */
    static boolean isOther(KobytePack pack, String version) {
        return pack.version != null && (version == null || !pack.version.equals(version.trim()));
    }
}
