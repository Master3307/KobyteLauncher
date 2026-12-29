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
package com.atlauncher.security;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Collections;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.TimeUnit;

import com.atlauncher.FileSystem;
import com.atlauncher.Gsons;
import com.atlauncher.annot.Json;
import com.atlauncher.constants.Constants;
import com.atlauncher.managers.LogManager;
import com.atlauncher.network.NetworkClient;
import com.google.gson.JsonParseException;

import okhttp3.CacheControl;

/**
 * Our own list of files that are known to be malware, and of good ones that look suspicious. It is on the website
 * (website/public/scanner/list.json), so that a new virus can be blocked without a new version of the launcher. The
 * whole list is downloaded and compared here, so the server never learns which mods somebody has.
 *
 * shortcut: only HTTPS says that the list is ours. Sign it like the updates once there is a key for those.
 */
final class ScannerList {
    private static final String URL = Constants.LAUNCHER_HOMEPAGE + "/scanner/list.json";
    /**
     * For when there is no internet
     */
    private static final Path COPY = FileSystem.CACHE.resolve("scanner_list.json");
    private static final long MAX_AGE = TimeUnit.HOURS.toNanos(3);

    private static ScannerList current;
    private static long loaded;

    @Json
    private static class Lists {
        /**
         * The name by the SHA-512 of the file
         */
        private Map<String, String> malware;
        private Map<String, String> fine;
    }

    private final Set<String> malware;
    private final Set<String> fine;

    private ScannerList(Lists lists) {
        this.malware = lists == null || lists.malware == null ? Collections.emptySet() : lists.malware.keySet();
        this.fine = lists == null || lists.fine == null ? Collections.emptySet() : lists.fine.keySet();
    }

    static ScannerList parse(String json) {
        return new ScannerList(Gsons.DEFAULT.fromJson(json, Lists.class));
    }

    /**
     * Not for Swing's thread. Never fails: without the list, the scanner still has its own signs.
     */
    static synchronized ScannerList get() {
        if (current != null && System.nanoTime() - loaded < MAX_AGE) {
            return current;
        }

        loaded = System.nanoTime();
        Lists lists = NetworkClient.getCached(URL, Lists.class,
            new CacheControl.Builder().maxAge(3, TimeUnit.HOURS).build());
        try {
            if (lists != null) {
                Files.write(COPY, Gsons.DEFAULT_SLIM.toJson(lists).getBytes(StandardCharsets.UTF_8));
                current = new ScannerList(lists);
            } else if (current == null) {
                current = Files.exists(COPY)
                    ? parse(new String(Files.readAllBytes(COPY), StandardCharsets.UTF_8)) : new ScannerList(null);
            }
        } catch (IOException | JsonParseException e) {
            LogManager.logStackTrace("Couldn't use the scanner's list", e, false);
            current = lists == null ? new ScannerList(null) : new ScannerList(lists);
        }
        return current;
    }

    /**
     * Changes what was found in a file to what the list knows about it. A file that is certainly malware stays that,
     * so nobody can use the list to let one through.
     */
    void apply(String sha512, Set<Sign> signs) {
        if (malware.contains(sha512)) {
            signs.add(Sign.KNOWN_MALWARE);
        } else if (fine.contains(sha512) && signs.stream().noneMatch(Sign::isCertain)) {
            signs.clear();
        }
    }
}
