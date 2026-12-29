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
import java.io.OutputStream;
import java.nio.file.Path;
import java.util.List;

/**
 * Where the synced files are. It is our server ({@link SyncApi}), and a folder in the tests.
 */
public interface SyncStorage {
    final class StoredFile {
        public String path;
        public long size;
        public long changed;
    }

    /**
     * Follows an upload.
     */
    interface Sent {
        void accept(long bytes) throws IOException;
    }

    /**
     * Every file of the account, in any order.
     */
    List<StoredFile> list() throws IOException;

    /**
     * Stores part of a file under a path, or replaces what is there.
     *
     * @param offset where the part starts, in bytes
     * @param size how long the part is, in bytes
     * @param sent hears how much of the part was sent so far, and can stop it with an exception
     */
    void put(String path, Path file, long offset, long size, Sent sent) throws IOException;

    /**
     * Writes a stored file to the stream, which stays open.
     */
    void get(String path, OutputStream out) throws IOException;

    /**
     * Deletes a stored file at once.
     */
    void delete(String path) throws IOException;
}
