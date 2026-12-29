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
import java.io.UnsupportedEncodingException;
import java.net.URLDecoder;
import java.net.URLEncoder;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/**
 * Something that is synced as a whole: the settings, a pack list, a world, a screenshot.
 */
public abstract class SyncItem {
    /**
     * The kind and the names, each safe to use in an address: "worlds/MyPack/New+World".
     */
    public final String key;

    /**
     * @param kind what the user can turn on or off, such as "worlds"
     * @param names where it belongs, such as the instance's folder and the world's
     */
    protected SyncItem(String kind, String... names) {
        StringBuilder builder = new StringBuilder(kind);
        for (String name : names) {
            builder.append('/').append(encode(name));
        }
        this.key = builder.toString();
    }

    /**
     * @return if this computer has it at the moment
     */
    public abstract boolean exists();

    /**
     * @return something short that changes whenever the content does
     */
    public abstract String getFingerprint() throws IOException;

    /**
     * @return about how many bytes will be uploaded, or 0 if that is too little to matter
     */
    public long getSize() throws IOException {
        return 0;
    }

    /**
     * Writes the content to a file that can be uploaded.
     *
     * @param progress to ask in between if the user stopped the sync, because packing a large world takes long
     */
    public abstract void write(Path file, SyncProgress progress) throws IOException;

    /**
     * Replaces the content on this computer with a downloaded one.
     */
    public abstract void read(Path file) throws IOException;

    /**
     * Two computers changed this. Keeps what was downloaded next to what this computer has.
     *
     * @return if this computer's content is the one to upload now
     */
    public abstract boolean keepBoth(Path file) throws IOException;

    /**
     * Makes a name safe to use as one part of a {@link #key}.
     */
    static String encode(String name) {
        try {
            String encoded = URLEncoder.encode(name, "UTF-8").replace("*", "%2A");
            // the server refuses names that end with a dot, because Windows can't have them
            return encoded.endsWith(".") ? encoded.substring(0, encoded.length() - 1) + "%2E" : encoded;
        } catch (UnsupportedEncodingException e) {
            throw new IllegalStateException(e);
        }
    }

    /**
     * @return the kind and the names, or null if one of them can't be the name of a file. They come from the server and
     *         must never point to another folder.
     */
    public static List<String> decode(String key) {
        List<String> names = new ArrayList<>();
        try {
            for (String part : key.split("/", -1)) {
                String name = URLDecoder.decode(part, "UTF-8");
                if (name.isEmpty() || name.equals(".") || name.equals("..") || name.matches("(?s).*[/\\\\\\x00].*")
                    || name.matches("[A-Za-z]:.*")) {
                    return null;
                }
                names.add(name);
            }
        } catch (IllegalArgumentException | UnsupportedEncodingException e) {
            return null;
        }
        return names;
    }
}
