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
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.EnumSet;

import com.atlauncher.Gsons;
import com.atlauncher.skins.SkinFile;
import com.atlauncher.skins.SkinLibrary;
import com.google.common.hash.Hashing;

/**
 * The user's collection of skins, as the same file that they can share. It is one item and not one for each skin, so
 * that a skin deleted on one computer is also gone on the others.
 */
public final class SkinsItem extends SyncItem {
    private final SkinLibrary library;

    public SkinsItem(SkinLibrary library) {
        super("skins");
        this.library = library;
    }

    @Override
    public boolean exists() {
        return !library.getSkins().isEmpty();
    }

    @Override
    public String getFingerprint() {
        return Hashing.sha256().hashString(Gsons.DEFAULT.toJson(library.getSkins()), StandardCharsets.UTF_8)
            .toString();
    }

    @Override
    public void write(Path file, SyncProgress progress) throws IOException {
        try (OutputStream out = Files.newOutputStream(file)) {
            SkinFile.write(library, library.getSkins(), EnumSet.allOf(SkinFile.Detail.class), out);
        }
    }

    @Override
    public void read(Path file) throws IOException {
        try (InputStream in = Files.newInputStream(file)) {
            library.replaceAll(SkinFile.read(in));
        }
    }

    /**
     * Skins that only the other computer has join the ones here, and all of them are uploaded.
     */
    @Override
    public boolean keepBoth(Path file) throws IOException {
        try (InputStream in = Files.newInputStream(file)) {
            library.addAll(SkinFile.read(in));
        }
        return true;
    }
}
