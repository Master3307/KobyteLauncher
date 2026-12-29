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
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import com.atlauncher.managers.LogManager;

/**
 * Reads the servers that Minecraft shows under Multiplayer. It keeps them in servers.dat, in its own NBT format:
 * tags with a type, a name and a value.
 */
public final class ServersDat {
    /**
     * The same limit as Minecraft's. Packs bring this file along, so it can have anything in it.
     */
    private static final int DEEPEST = 512;

    /**
     * The addresses with the names people gave them, in Minecraft's order. Empty if there is no such file or it is
     * broken.
     */
    public static Map<String, String> read(Path file) {
        Map<String, String> servers = new LinkedHashMap<>();

        if (!Files.isRegularFile(file)) {
            return servers;
        }

        try (DataInputStream in = new DataInputStream(new ByteArrayInputStream(Files.readAllBytes(file)))) {
            int type = in.readUnsignedByte();
            in.readUTF(); // the name of the outermost tag, which is always empty
            Object root = readValue(in, type, 0);
            Object list = root instanceof Map ? ((Map<?, ?>) root).get("servers") : null;

            if (list instanceof List) {
                for (Object entry : (List<?>) list) {
                    Map<?, ?> server = entry instanceof Map ? (Map<?, ?>) entry : new HashMap<>();
                    Object address = server.get("ip");

                    // the hidden ones are only there because someone connected to them directly
                    if (address instanceof String && !Byte.valueOf((byte) 1).equals(server.get("hidden"))) {
                        Object name = server.get("name");
                        // § and a letter are Minecraft's codes for colours
                        servers.put((String) address,
                            name instanceof String ? ((String) name).replaceAll("§.", "") : "");
                    }
                }
            }
        } catch (IOException e) {
            LogManager.logStackTrace("Couldn't read the servers in " + file, e);
        }

        return servers;
    }

    /** Reads a value. Numbers and arrays that nobody needs here are skipped and come back as null. */
    static Object readValue(DataInputStream in, int type, int depth) throws IOException {
        if (depth > DEEPEST) {
            throw new IOException("Too many tags inside each other");
        }

        switch (type) {
            case 1:
                return in.readByte();
            case 2:
                return skip(in, 2);
            case 3:
            case 5:
                return skip(in, 4);
            case 4:
            case 6:
                return skip(in, 8);
            case 7:
                return skip(in, in.readInt());
            case 8:
                return in.readUTF();
            case 9:
                int entryType = in.readUnsignedByte();
                int size = in.readInt();
                List<Object> list = new ArrayList<>();
                // an entry of type 0 has no bytes, so without this check the size could be made up
                for (int i = 0; i < size && entryType != 0; i++) {
                    list.add(readValue(in, entryType, depth + 1));
                }
                return list;
            case 10:
                Map<String, Object> tags = new HashMap<>();
                for (int tag = in.readUnsignedByte(); tag != 0; tag = in.readUnsignedByte()) {
                    String name = in.readUTF();
                    tags.put(name, readValue(in, tag, depth + 1));
                }
                return tags;
            case 11:
                return skip(in, in.readInt() * 4L);
            case 12:
                return skip(in, in.readInt() * 8L);
            default:
                throw new IOException("Unknown tag " + type);
        }
    }

    /**
     * Always returns null, so that readValue() can return it. Throws if there are fewer bytes than the file claims.
     */
    private static Object skip(DataInputStream in, long bytes) throws IOException {
        if (bytes < 0 || in.skip(bytes) != bytes) {
            throw new IOException("The file ends too early");
        }

        return null;
    }

    private ServersDat() {
    }
}
