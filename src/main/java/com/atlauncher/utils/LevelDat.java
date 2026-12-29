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
package com.atlauncher.utils;

import java.io.ByteArrayInputStream;
import java.io.DataInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import java.util.zip.GZIPInputStream;

import javax.annotation.Nullable;

import com.atlauncher.managers.LogManager;
import com.google.common.io.ByteStreams;

/**
 * Reads which version of Minecraft a world was last played with. Minecraft can open worlds from older versions, but it
 * breaks those from newer ones.
 */
public final class LevelDat {
    /**
     * More than any real one has, so that a broken file can't fill the memory
     */
    private static final int BIGGEST = 64 * 1024 * 1024;

    private LevelDat() {
    }

    /**
     * @param world its folder
     * @return like "1.21.4", or null if the file doesn't say it. Minecraft has only written it since 1.9.
     */
    @Nullable
    public static String getVersion(Path world) {
        try {
            Object name = get(get(read(world.resolve("level.dat")), "Version"), "Name");
            return name instanceof String ? (String) name : null;
        } catch (IOException | RuntimeException e) {
            LogManager.warn("Couldn't read the version of the world " + world + ": " + e);
            return null;
        }
    }

    /**
     * @param file level.dat or the copy Minecraft keeps of it
     * @return if Minecraft can open the world with it
     */
    public static boolean isReadable(Path file) {
        try {
            return read(file) != null;
        } catch (IOException | RuntimeException e) {
            return false;
        }
    }

    @Nullable
    private static Object read(Path level) throws IOException {
        try (InputStream file = Files.newInputStream(level);
             InputStream unpacked = ByteStreams.limit(new GZIPInputStream(file), BIGGEST)) {
            DataInputStream in = new DataInputStream(new ByteArrayInputStream(ByteStreams.toByteArray(unpacked)));
            int type = in.readUnsignedByte();
            in.readUTF(); // the name of the outermost tag, which is always empty
            return get(ServersDat.readValue(in, type, 0), "Data");
        }
    }

    @Nullable
    private static Object get(@Nullable Object tag, String name) {
        return tag instanceof Map ? ((Map<?, ?>) tag).get(name) : null;
    }
}
