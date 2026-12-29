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

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.io.ByteArrayOutputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** The list of servers comes from the game or from a pack, so it can also be broken. */
public class ServersDatTest {
    @TempDir
    Path folder;

    /**
     * Writes a tag with a text, which has the number 8.
     */
    private static void text(DataOutputStream out, String name, String value) throws IOException {
        out.writeByte(8);
        out.writeUTF(name);
        out.writeUTF(value);
    }

    /**
     * A list like Minecraft writes it: a compound (10) with a list (9) of compounds, each ended by a 0.
     */
    private static byte[] twoServersAndAHiddenOne() throws IOException {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        DataOutputStream out = new DataOutputStream(bytes);
        out.writeByte(10);
        out.writeUTF("");
        out.writeByte(9);
        out.writeUTF("servers");
        out.writeByte(10);
        out.writeInt(3);

        text(out, "name", "§6Größe");
        text(out, "ip", "one.example.com");
        out.writeByte(1);
        out.writeUTF("acceptTextures");
        out.writeByte(1);
        out.writeByte(0);

        out.writeByte(11); // numbers that the launcher doesn't need
        out.writeUTF("other");
        out.writeInt(2);
        out.writeLong(0);
        text(out, "ip", "two.example.com:25566");
        out.writeByte(0);

        text(out, "ip", "hidden.example.com");
        out.writeByte(1);
        out.writeUTF("hidden");
        out.writeByte(1);
        out.writeByte(0);

        out.writeByte(0);
        return bytes.toByteArray();
    }

    private String read(byte[] bytes) throws IOException {
        return ServersDat.read(Files.write(folder.resolve("servers.dat"), bytes)).toString();
    }

    @Test
    public void testReadsTheServers() throws IOException {
        assertEquals("{one.example.com=Größe, two.example.com:25566=}", read(twoServersAndAHiddenOne()));
    }

    @Test
    public void testBrokenFilesHaveNoServers() throws IOException {
        byte[] bytes = twoServersAndAHiddenOne();
        assertEquals("{}", ServersDat.read(folder.resolve("missing.dat")).toString());
        for (int length = 0; length < bytes.length; length++) {
            assertEquals("{}", read(Arrays.copyOf(bytes, length)));
        }
        // a list with far too many entries that need no space, and lists inside lists without an end
        assertEquals("{}", read(new byte[] { 9, 0, 0, 0, 0x7F, -1, -1, -1 }));
        byte[] deep = new byte[50000];
        Arrays.fill(deep, (byte) 9);
        deep[1] = deep[2] = 0;
        assertEquals("{}", read(deep));
    }
}
