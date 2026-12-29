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
package com.atlauncher.sync;

import java.io.IOException;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.attribute.PosixFilePermissions;
import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

import com.atlauncher.Gsons;
import com.atlauncher.managers.LogManager;
import com.google.gson.JsonParseException;

/**
 * What this computer knows about sync, saved in configs/sync.json. This file is never synced itself.
 */
public final class SyncState {
    /**
     * The state both sides were in after the last sync.
     */
    static final class Known {
        /**
         * The hash of the content on the server.
         */
        String version;
        /**
         * See {@link SyncItem#getFingerprint()}.
         */
        String fingerprint;

        Known(String version, String fingerprint) {
            this.version = version;
            this.fingerprint = fingerprint;
        }
    }

    /**
     * The key to the user's synced files, null while sync is off.
     */
    public String token;
    /**
     * What the user chose to sync. The kinds are in {@link com.atlauncher.managers.SyncManager}.
     */
    public Set<String> kinds = new TreeSet<>(Arrays.asList("settings", "packs", "skins"));
    /**
     * In milliseconds, or 0 if there was none yet.
     */
    public long lastSync;
    /**
     * Which version of each item this computer and the server had in common last.
     */
    final Map<String, Known> known = new HashMap<>();

    private transient Path file;

    /**
     * Reads the file, or starts with sync turned off if there is none or it is broken.
     */
    public static SyncState load(Path file) {
        SyncState state = null;
        if (Files.exists(file)) {
            try (Reader reader = Files.newBufferedReader(file)) {
                state = Gsons.DEFAULT.fromJson(reader, SyncState.class);
            } catch (IOException | JsonParseException e) {
                LogManager.logStackTrace("Failed to read the sync settings", e, false);
            }
        }

        state = state == null ? new SyncState() : state;
        state.file = file;
        return state;
    }

    /**
     * Treats an item as if it had never been on this computer.
     */
    public void forget(String key) {
        known.remove(key);
    }

    /**
     * Forgets the account and everything about it, but not what the user chose to sync.
     */
    public void disconnect() {
        token = null;
        lastSync = 0;
        known.clear();
    }

    /**
     * Writes a new file first and then swaps it, so that a crash can't leave half a file.
     */
    public void save() throws IOException {
        Path fresh = file.resolveSibling(file.getFileName() + ".new");
        Files.deleteIfExists(fresh);
        if (Files.getFileStore(file.toAbsolutePath().getParent()).supportsFileAttributeView("posix")) {
            // others on this computer must not read the token
            Files.createFile(fresh, PosixFilePermissions.asFileAttribute(PosixFilePermissions.fromString("rw-------")));
        }
        Files.write(fresh, Gsons.DEFAULT.toJson(this).getBytes(StandardCharsets.UTF_8));
        Files.move(fresh, file, StandardCopyOption.REPLACE_EXISTING);
    }
}
